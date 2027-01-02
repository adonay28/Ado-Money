package ado.adomoney.sync;

import ado.adomoney.category.Category;
import ado.adomoney.category.CategoryAlreadyExistsException;
import ado.adomoney.category.CategoryNotFoundException;
import ado.adomoney.category.CategoryRepository;
import ado.adomoney.category.CategoryRequest;
import ado.adomoney.category.CategoryService;
import ado.adomoney.debt.CreateDebtRequest;
import ado.adomoney.debt.Debt;
import ado.adomoney.debt.DebtRepository;
import ado.adomoney.fixedexpense.CreateFixedExpenseRequest;
import ado.adomoney.fixedexpense.FixedExpense;
import ado.adomoney.fixedexpense.FixedExpenseRepository;
import ado.adomoney.movement.CreateMovementRequest;
import ado.adomoney.movement.Movement;
import ado.adomoney.movement.MovementConversionService;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.period.CreatePeriodRequest;
import ado.adomoney.period.Period;
import ado.adomoney.period.PeriodRepository;
import ado.adomoney.period.PeriodService;
import ado.adomoney.persistence.SyncEntity;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import static ado.adomoney.sync.SyncContracts.PushOperation;
import static ado.adomoney.sync.SyncContracts.PushResult;

@Service
public class SyncMutationService {

    private final SyncOperationRepository operationRepository;
    private final MovementRepository movementRepository;
    private final PeriodRepository periodRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final DebtRepository debtRepository;
    private final CategoryRepository categoryRepository;
    private final CategoryService categoryService;
    private final MovementConversionService conversionService;
    private final ChangeLogService changeLogService;
    private final Validator validator;
    private final ObjectMapper objectMapper;

    public SyncMutationService(
            SyncOperationRepository operationRepository,
            MovementRepository movementRepository,
            PeriodRepository periodRepository,
            FixedExpenseRepository fixedExpenseRepository,
            DebtRepository debtRepository,
            CategoryRepository categoryRepository,
            CategoryService categoryService,
            MovementConversionService conversionService,
            ChangeLogService changeLogService,
            Validator validator,
            ObjectMapper objectMapper) {
        this.operationRepository = operationRepository;
        this.movementRepository = movementRepository;
        this.periodRepository = periodRepository;
        this.fixedExpenseRepository = fixedExpenseRepository;
        this.debtRepository = debtRepository;
        this.categoryRepository = categoryRepository;
        this.categoryService = categoryService;
        this.conversionService = conversionService;
        this.changeLogService = changeLogService;
        this.validator = validator;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PushResult process(String deviceId, PushOperation operation) {
        String requestHash = SyncSecurity.sha256(objectMapper.writeValueAsString(operation));
        var previous = operationRepository.findById(operation.opId());
        if (previous.isPresent()) {
            SyncOperation stored = previous.get();
            if (!stored.getDeviceId().equals(deviceId) || !stored.getRequestHash().equals(requestHash)) {
                return rejected(operation.opId(), "opId ya fue utilizado con otro contenido");
            }
            PushResult original = objectMapper.readValue(stored.getResponseJson(), PushResult.class);
            return new PushResult(operation.opId(), PushStatus.DUPLICATE, original.changeSeq(), original.message());
        }

        try {
            validateOperationIdentity(operation);
            String entityId = entityId(operation.payload());
            String timestamp = timestamp(operation.clientTs());
            String opType = operation.opType().toLowerCase(Locale.ROOT);
            SyncEntity current = find(operation.entity(), entityId);

            if ("create".equals(opType)) {
                if (current != null) {
                    throw new SyncRejectedException("Ya existe la entidad con id " + entityId);
                }
                SyncEntity created = create(operation.entity(), entityId, operation.payload());
                created.initializeFromSync(timestamp, operation.opId());
                SyncEntity saved = save(operation.entity(), created);
                ChangeLogEntry change = changeLogService.record(
                        operation.entity(), saved, ChangeOperation.UPSERT, deviceId);
                return store(deviceId, operation, requestHash,
                        new PushResult(operation.opId(), PushStatus.APPLIED, change.getSeq(), null));
            }

            if (current == null) {
                throw new SyncRejectedException("No existe la entidad con id " + entityId);
            }
            if (isStale(current, timestamp, operation.opId())) {
                return store(deviceId, operation, requestHash,
                        new PushResult(operation.opId(), PushStatus.STALE, null,
                                "Existe una versión más reciente en el host"));
            }

            ChangeOperation changeOperation;
            if ("update".equals(opType)) {
                update(operation.entity(), current, operation.payload());
                current.applyRemoteMutation(timestamp, operation.opId());
                changeOperation = ChangeOperation.UPSERT;
            } else if ("delete".equals(opType)) {
                current.applyRemoteDelete(timestamp, operation.opId());
                if (SyncEntityTypes.CATEGORY.equals(operation.entity())) {
                    categoryService.clearAssignments(entityId);
                }
                changeOperation = ChangeOperation.DELETE;
            } else {
                throw new SyncRejectedException("opType debe ser create, update o delete");
            }

            SyncEntity saved = save(operation.entity(), current);
            ChangeLogEntry change = changeLogService.record(operation.entity(), saved, changeOperation, deviceId);
            return store(deviceId, operation, requestHash,
                    new PushResult(operation.opId(), PushStatus.APPLIED, change.getSeq(), null));
        } catch (SyncRejectedException exception) {
            return rejected(operation.opId(), exception.getMessage());
        }
    }

    private PushResult store(
            String deviceId,
            PushOperation operation,
            String requestHash,
            PushResult result) {
        SyncOperation stored = new SyncOperation(
                operation.opId(),
                deviceId,
                requestHash,
                objectMapper.writeValueAsString(result),
                Instant.now().toString());
        operationRepository.saveAndFlush(stored);
        return result;
    }

    private PushResult rejected(String opId, String message) {
        return new PushResult(opId, PushStatus.REJECTED, null, message);
    }

    private void validateOperationIdentity(PushOperation operation) {
        uuid(operation.opId(), "opId");
        if (!SyncEntityTypes.MOVEMENT.equals(operation.entity())
                && !SyncEntityTypes.PERIOD.equals(operation.entity())
                && !SyncEntityTypes.FIXED_EXPENSE.equals(operation.entity())
                && !SyncEntityTypes.DEBT.equals(operation.entity())
                && !SyncEntityTypes.CATEGORY.equals(operation.entity())) {
            throw new SyncRejectedException("Entidad desconocida: " + operation.entity());
        }
        if (!operation.opType().equalsIgnoreCase("create")
                && !operation.opType().equalsIgnoreCase("update")
                && !operation.opType().equalsIgnoreCase("delete")) {
            throw new SyncRejectedException("opType debe ser create, update o delete");
        }
    }

    private String entityId(JsonNode payload) {
        return uuid(requiredText(payload, "id"), "id");
    }

    private String uuid(String value, String field) {
        try {
            return UUID.fromString(value).toString();
        } catch (RuntimeException exception) {
            throw new SyncRejectedException(field + " debe ser un UUID válido", exception);
        }
    }

    private String timestamp(String value) {
        try {
            return Instant.parse(value).toString();
        } catch (RuntimeException exception) {
            throw new SyncRejectedException("clientTs debe ser una fecha ISO-8601 UTC válida", exception);
        }
    }

    private boolean isStale(SyncEntity current, String incomingTimestamp, String incomingOpId) {
        int timeComparison;
        try {
            timeComparison = Instant.parse(incomingTimestamp).compareTo(Instant.parse(current.getUpdatedAt()));
        } catch (RuntimeException exception) {
            throw new SyncRejectedException("La entidad tiene updatedAt inválido", exception);
        }
        if (timeComparison < 0) {
            return true;
        }
        return timeComparison == 0 && incomingOpId.compareTo(current.getLastOpId()) <= 0;
    }

    private SyncEntity find(String entityType, String id) {
        return switch (entityType) {
            case SyncEntityTypes.MOVEMENT -> movementRepository.findById(id).orElse(null);
            case SyncEntityTypes.PERIOD -> periodRepository.findById(id).orElse(null);
            case SyncEntityTypes.FIXED_EXPENSE -> fixedExpenseRepository.findById(id).orElse(null);
            case SyncEntityTypes.DEBT -> debtRepository.findById(id).orElse(null);
            case SyncEntityTypes.CATEGORY -> categoryRepository.findById(id).orElse(null);
            default -> throw new SyncRejectedException("Entidad desconocida: " + entityType);
        };
    }

    private SyncEntity save(String entityType, SyncEntity entity) {
        return switch (entityType) {
            case SyncEntityTypes.MOVEMENT -> movementRepository.saveAndFlush((Movement) entity);
            case SyncEntityTypes.PERIOD -> periodRepository.saveAndFlush((Period) entity);
            case SyncEntityTypes.FIXED_EXPENSE -> fixedExpenseRepository.saveAndFlush((FixedExpense) entity);
            case SyncEntityTypes.DEBT -> debtRepository.saveAndFlush((Debt) entity);
            case SyncEntityTypes.CATEGORY -> categoryRepository.saveAndFlush((Category) entity);
            default -> throw new SyncRejectedException("Entidad desconocida: " + entityType);
        };
    }

    private SyncEntity create(String entityType, String id, JsonNode payload) {
        return switch (entityType) {
            case SyncEntityTypes.MOVEMENT -> {
                CreateMovementRequest request = request(payload, CreateMovementRequest.class);
                validatePeriod(request.periodId());
                String fixedExpenseId = optionalText(payload, "fixedExpenseId");
                if (fixedExpenseId != null) {
                    fixedExpenseId = uuid(fixedExpenseId, "fixedExpenseId");
                    if (!fixedExpenseRepository.existsByIdAndDeletedAtIsNull(fixedExpenseId)) {
                        throw new SyncRejectedException("El gasto fijo no existe");
                    }
                }
                Movement movement = new Movement(
                        id,
                        request.type(),
                        request.date(),
                        request.description().trim(),
                        request.originalAmount(),
                        request.currency(),
                        storedRate(request),
                        conversionService.toCop(
                                request.originalAmount(), request.currency(), request.exchangeRateCop()),
                        request.periodId());
                movement.linkFixedExpense(fixedExpenseId);
                movement.assignCategory(validatedCategory(optionalText(payload, "categoryId")));
                yield movement;
            }
            case SyncEntityTypes.PERIOD -> {
                CreatePeriodRequest request = request(payload, CreatePeriodRequest.class);
                if (periodRepository.existsByStartDateAndDeletedAtIsNull(request.startDate())) {
                    throw new SyncRejectedException("Ya existe una quincena con esa fecha de inicio");
                }
                yield new Period(id, request.startDate(), request.startDate().plusDays(PeriodService.PERIOD_DAYS - 1L));
            }
            case SyncEntityTypes.FIXED_EXPENSE -> {
                CreateFixedExpenseRequest request = request(payload, CreateFixedExpenseRequest.class);
                FixedExpense fixedExpense = new FixedExpense(
                        id,
                        request.description().trim(),
                        request.originalAmount(),
                        request.currency());
                fixedExpense.assignCategory(validatedCategory(request.categoryId()));
                fixedExpense.assignDueDay(request.dueDay());
                fixedExpense.assignIcon(request.icon());
                Integer sortOrder = optionalInt(payload, "sortOrder");
                fixedExpense.assignSortOrder(sortOrder == null
                        ? fixedExpenseRepository.findMaxSortOrder() + 1
                        : sortOrder);
                yield fixedExpense;
            }
            case SyncEntityTypes.DEBT -> {
                CreateDebtRequest request = request(payload, CreateDebtRequest.class);
                yield new Debt(
                        id,
                        request.description().trim(),
                        request.originalAmount(),
                        request.currency(),
                        storedRate(request),
                        conversionService.toCop(
                                request.originalAmount(), request.currency(), request.exchangeRateCop()));
            }
            case SyncEntityTypes.CATEGORY -> {
                CategoryRequest request = request(payload, CategoryRequest.class);
                String name = request.name().trim();
                rejectDuplicateName(name, id);
                yield new Category(id, name, request.icon());
            }
            default -> throw new SyncRejectedException("Entidad desconocida: " + entityType);
        };
    }

    private void update(String entityType, SyncEntity entity, JsonNode payload) {
        switch (entityType) {
            case SyncEntityTypes.MOVEMENT -> {
                CreateMovementRequest request = request(payload, CreateMovementRequest.class);
                validatePeriod(request.periodId());
                ((Movement) entity).update(
                        request.type(),
                        request.date(),
                        request.description().trim(),
                        request.originalAmount(),
                        request.currency(),
                        storedRate(request),
                        conversionService.toCop(
                                request.originalAmount(), request.currency(), request.exchangeRateCop()),
                        request.periodId());
                ((Movement) entity).assignCategory(validatedCategory(request.categoryId()));
            }
            case SyncEntityTypes.PERIOD -> {
                CreatePeriodRequest request = request(payload, CreatePeriodRequest.class);
                Period period = (Period) entity;
                if (!period.getStartDate().equals(request.startDate())
                        && periodRepository.existsByStartDateAndDeletedAtIsNull(request.startDate())) {
                    throw new SyncRejectedException("Ya existe una quincena con esa fecha de inicio");
                }
                period.update(request.startDate(), request.startDate().plusDays(PeriodService.PERIOD_DAYS - 1L));
            }
            case SyncEntityTypes.FIXED_EXPENSE -> {
                CreateFixedExpenseRequest request = request(payload, CreateFixedExpenseRequest.class);
                FixedExpense fixedExpense = (FixedExpense) entity;
                fixedExpense.update(
                        request.description().trim(), request.originalAmount(), request.currency());
                fixedExpense.assignCategory(validatedCategory(request.categoryId()));
                fixedExpense.assignDueDay(request.dueDay());
                if (request.icon() != null) {
                    fixedExpense.assignIcon(request.icon());
                }
                Integer sortOrder = optionalInt(payload, "sortOrder");
                if (sortOrder != null) {
                    fixedExpense.assignSortOrder(sortOrder);
                }
            }
            case SyncEntityTypes.DEBT -> {
                CreateDebtRequest request = request(payload, CreateDebtRequest.class);
                ((Debt) entity).update(
                        request.description().trim(),
                        request.originalAmount(),
                        request.currency(),
                        storedRate(request),
                        conversionService.toCop(
                                request.originalAmount(), request.currency(), request.exchangeRateCop()));
            }
            case SyncEntityTypes.CATEGORY -> {
                CategoryRequest request = request(payload, CategoryRequest.class);
                String name = request.name().trim();
                rejectDuplicateName(name, entity.getId());
                ((Category) entity).update(name, request.icon());
            }
            default -> throw new SyncRejectedException("Entidad desconocida: " + entityType);
        }
    }

    private String validatedCategory(String categoryId) {
        if (categoryId == null || categoryId.isBlank()) {
            return null;
        }
        String uuid = uuid(categoryId, "categoryId");
        try {
            categoryService.validateAssignable(uuid);
        } catch (CategoryNotFoundException exception) {
            throw new SyncRejectedException("La categoría no existe", exception);
        }
        return uuid;
    }

    private void rejectDuplicateName(String name, String ownId) {
        try {
            categoryService.validateUniqueName(name, ownId);
        } catch (CategoryAlreadyExistsException exception) {
            throw new SyncRejectedException(exception.getMessage(), exception);
        }
    }

    private <T> T request(JsonNode payload, Class<T> requestType) {
        T request;
        try {
            request = objectMapper.treeToValue(payload, requestType);
        } catch (RuntimeException exception) {
            throw new SyncRejectedException("payload inválido: " + exception.getMessage(), exception);
        }
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                    .sorted()
                    .reduce((left, right) -> left + "; " + right)
                    .orElse("Validación incorrecta");
            throw new SyncRejectedException(message);
        }
        return request;
    }

    private void validatePeriod(String periodId) {
        if (periodId != null) {
            String uuid = uuid(periodId, "periodId");
            if (!periodRepository.existsByIdAndDeletedAtIsNull(uuid)) {
                throw new SyncRejectedException("La quincena no existe");
            }
        }
    }

    private BigDecimal storedRate(CreateMovementRequest request) {
        return request.currency().requiresCopRate() ? request.exchangeRateCop() : null;
    }

    private BigDecimal storedRate(CreateDebtRequest request) {
        return request.currency().requiresCopRate() ? request.exchangeRateCop() : null;
    }

    private String requiredText(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        if (value == null || value.isNull() || value.asText().isBlank()) {
            throw new SyncRejectedException(field + " es obligatorio");
        }
        return value.asText();
    }

    private String optionalText(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private Integer optionalInt(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isIntegralNumber() || !value.canConvertToInt()) {
            throw new SyncRejectedException(field + " debe ser un entero");
        }
        return value.intValue();
    }

}
