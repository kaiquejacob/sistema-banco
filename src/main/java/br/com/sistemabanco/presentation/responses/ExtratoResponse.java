package br.com.sistemabanco.presentation.responses;

import br.com.sistemabanco.domain.model.TipoConta;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

public record ExtratoResponse(
        String cpf,
        String titular,
        TipoConta tipo,
        BigDecimal saldo,
        EnderecoResponse endereco,
        List<TransacaoResponse> transacoes,
        DetalhesResponse detalhes,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer pagina,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer tamanho,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long total,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long totalDePaginas
) {
}