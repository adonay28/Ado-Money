package ado.adomoney.fixedexpense;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Acepta solo un entero JSON o nulo. Un decimal o un texto no se convierten a día.
 */
public class StrictDueDayDeserializer extends ValueDeserializer<Integer> {

    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) {
        JsonToken token = parser.currentToken();
        if (token == JsonToken.VALUE_NULL) {
            return null;
        }
        if (token == JsonToken.VALUE_NUMBER_INT) {
            return parser.getIntValue();
        }
        throw MismatchedInputException.from(
                parser,
                Integer.class,
                "El día de vencimiento debe ser un entero de 1 a 31");
    }
}
