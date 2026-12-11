package br.com.leme.transaction;

import jakarta.validation.constraints.NotBlank;

/** remember: cria uma regra e aplica às transações parecidas que não foram corrigidas à mão. */
public record SetCategoryRequest(@NotBlank(message = "Informe a categoria.") String category, boolean remember) {
}
