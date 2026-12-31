import 'package:material_ui/material_ui.dart';

import '../models/entities.dart';
import '../services/money.dart';

final class ExpenseFormData {
  const ExpenseFormData({
    required this.description,
    required this.amount,
    required this.currency,
    required this.periodId,
    this.exchangeRate,
    this.date,
  });

  final String description;
  final String amount;
  final String currency;
  final String periodId;
  final String? exchangeRate;
  final String? date;
}

final class ExpenseForm extends StatefulWidget {
  const ExpenseForm({
    super.key,
    required this.periods,
    required this.initialPeriodId,
    required this.onSubmit,
  });

  final List<Period> periods;
  final String initialPeriodId;
  final Future<void> Function(ExpenseFormData data) onSubmit;

  @override
  State<ExpenseForm> createState() => _ExpenseFormState();
}

class _ExpenseFormState extends State<ExpenseForm> {
  final _formKey = GlobalKey<FormState>();
  final _description = TextEditingController();
  final _amount = TextEditingController();
  final _rate = TextEditingController();
  late String _periodId = widget.initialPeriodId;
  String _currency = 'COP';
  String? _date;
  bool _submitting = false;
  String? _error;

  @override
  void dispose() {
    _description.dispose();
    _amount.dispose();
    _rate.dispose();
    super.dispose();
  }

  String? _amountValidator(String? value) {
    try {
      Money.parseInput(value ?? '', label: 'El importe');
      return null;
    } on FormatException catch (error) {
      return error.message;
    }
  }

  String? _rateValidator(String? value) {
    if (_currency == 'COP') return null;
    try {
      Money.parseInput(value ?? '', label: 'La tasa');
      return null;
    } on FormatException catch (error) {
      return error.message;
    }
  }

  Future<void> _pickDate() async {
    final now = DateTime.now();
    final selected = await showDatePicker(
      context: context,
      initialDate: _date == null ? now : DateTime.parse(_date!),
      firstDate: DateTime(2000),
      lastDate: DateTime(2100),
      helpText: 'Fecha del gasto (opcional)',
      cancelText: 'Cancelar',
    );
    if (selected != null && mounted) {
      setState(() {
        _date = selected.toIso8601String().substring(0, 10);
      });
    }
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _submitting = true;
      _error = null;
    });
    try {
      await widget.onSubmit(
        ExpenseFormData(
          description: _description.text,
          amount: _amount.text,
          currency: _currency,
          exchangeRate: _currency == 'COP' ? null : _rate.text,
          periodId: _periodId,
          date: _date,
        ),
      );
    } on Object catch (error) {
      if (!mounted) return;
      setState(() {
        _error = error is FormatException ? error.message : error.toString();
        _submitting = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return Form(
      key: _formKey,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            'Agregar gasto',
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          const SizedBox(height: 16),
          TextFormField(
            key: const Key('expense-description'),
            controller: _description,
            enabled: !_submitting,
            maxLength: 255,
            textCapitalization: TextCapitalization.sentences,
            decoration: const InputDecoration(
              labelText: 'Descripción',
              hintText: 'Ej. Almuerzo',
              border: OutlineInputBorder(),
            ),
            validator: (value) => value == null || value.trim().isEmpty
                ? 'La descripción es obligatoria.'
                : null,
          ),
          const SizedBox(height: 8),
          TextFormField(
            key: const Key('expense-amount'),
            controller: _amount,
            enabled: !_submitting,
            keyboardType: const TextInputType.numberWithOptions(decimal: true),
            decoration: const InputDecoration(
              labelText: 'Importe original',
              helperText: 'Puedes usar coma decimal y punto para miles.',
              border: OutlineInputBorder(),
            ),
            validator: _amountValidator,
          ),
          const SizedBox(height: 12),
          DropdownButtonFormField<String>(
            key: const Key('expense-currency'),
            initialValue: _currency,
            decoration: const InputDecoration(
              labelText: 'Moneda',
              border: OutlineInputBorder(),
            ),
            items: const [
              DropdownMenuItem(value: 'COP', child: Text('COP')),
              DropdownMenuItem(value: 'USD', child: Text('USD')),
              DropdownMenuItem(value: 'EUR', child: Text('EUR')),
            ],
            onChanged: _submitting
                ? null
                : (value) => setState(() => _currency = value ?? 'COP'),
          ),
          if (_currency != 'COP') ...[
            const SizedBox(height: 12),
            TextFormField(
              key: const Key('expense-rate'),
              controller: _rate,
              enabled: !_submitting,
              keyboardType: const TextInputType.numberWithOptions(
                decimal: true,
              ),
              decoration: InputDecoration(
                labelText: 'Tasa COP por $_currency',
                helperText:
                    'La capturas manualmente; no se consulta una tasa externa.',
                border: const OutlineInputBorder(),
              ),
              validator: _rateValidator,
            ),
          ],
          const SizedBox(height: 12),
          DropdownButtonFormField<String>(
            key: const Key('expense-period'),
            initialValue: _periodId,
            decoration: const InputDecoration(
              labelText: 'Quincena',
              border: OutlineInputBorder(),
            ),
            items: widget.periods
                .map(
                  (period) => DropdownMenuItem(
                    value: period.id,
                    child: Text('${period.startDate} — ${period.endDate}'),
                  ),
                )
                .toList(),
            onChanged: _submitting
                ? null
                : (value) {
                    if (value != null) setState(() => _periodId = value);
                  },
          ),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: _submitting ? null : _pickDate,
            icon: const Icon(Icons.calendar_today),
            label: Text(_date == null ? 'Fecha (opcional)' : 'Fecha: $_date'),
          ),
          if (_date != null)
            TextButton(
              onPressed: _submitting
                  ? null
                  : () => setState(() => _date = null),
              child: const Text('Quitar fecha'),
            ),
          if (_error != null) ...[
            const SizedBox(height: 8),
            Text(
              _error!,
              style: TextStyle(color: Theme.of(context).colorScheme.error),
            ),
          ],
          const SizedBox(height: 16),
          FilledButton(
            key: const Key('expense-submit'),
            onPressed: _submitting ? null : _submit,
            child: Text(_submitting ? 'Guardando…' : 'Guardar gasto'),
          ),
          const SizedBox(height: 8),
          const Text(
            'Se guarda en este teléfono aunque no haya conexión y queda pendiente de sincronizar.',
            textAlign: TextAlign.center,
            style: TextStyle(fontSize: 12),
          ),
        ],
      ),
    );
  }
}
