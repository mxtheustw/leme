package br.com.leme.transaction;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
class CategorySourceConverter implements AttributeConverter<CategorySource, String> {

    @Override
    public String convertToDatabaseColumn(CategorySource source) {
        return source == null ? null : source.dbValue();
    }

    @Override
    public CategorySource convertToEntityAttribute(String value) {
        return value == null ? null : CategorySource.fromDbValue(value);
    }
}
