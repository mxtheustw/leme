package br.com.leme.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Conexão do Meu Pluggy: o id do item é um UUID; o nome é opcional. */
public record AddItemRequest(
        @NotBlank(message = "Informe o ID do item.")
        @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "O ID do item deve ser um UUID (36 caracteres).")
        String itemId,

        @Size(max = 60, message = "O nome pode ter até 60 caracteres.")
        String label
) {
}
