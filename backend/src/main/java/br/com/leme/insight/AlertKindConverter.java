package br.com.leme.insight;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
class AlertKindConverter implements AttributeConverter<AlertKind, String> {

    @Override
    public String convertToDatabaseColumn(AlertKind kind) {
        return kind == null ? null : kind.dbValue();
    }

    @Override
    public AlertKind convertToEntityAttribute(String value) {
        return value == null ? null : AlertKind.fromDbValue(value);
    }
}
