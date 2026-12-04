package br.com.sistemabanco.presentation.responses;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DetalhesResponse(
        BigDecimal rendimentoMensalEstimado,
        BigDecimal taxaAdministracao
) {
}