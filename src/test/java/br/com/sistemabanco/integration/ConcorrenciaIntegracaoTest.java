package br.com.sistemabanco.integration;

import br.com.sistemabanco.application.ContaService;
import br.com.sistemabanco.domain.exception.ConflitoConcorrenciaException;
import br.com.sistemabanco.domain.exception.SaldoInsuficienteException;
import br.com.sistemabanco.domain.model.ContaCorrente;
import br.com.sistemabanco.domain.model.Endereco;
import br.com.sistemabanco.domain.model.TipoTransacao;
import br.com.sistemabanco.domain.repository.ContaDAO;
import br.com.sistemabanco.domain.repository.CredencialDAO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ConcorrenciaIntegracaoTest {

    private static final String CPF = "52998224725";
    private static final String SENHA = "SenhaTeste#1";

    @Autowired
    private ContaService contaService;

    @MockitoSpyBean
    private ContaDAO contaDAO;

    @Autowired
    private CredencialDAO credencialDAO;

    @BeforeAll
    void prepararConta() {
        Endereco endereco = new Endereco("01001000", "Praca da Se", "Se", "Sao Paulo", "SP");

        contaDAO.salvar(
                new ContaCorrente("Cliente Concorrente", new BigDecimal("5000.00"), CPF, "concorrente@example.com", endereco)
        );

        credencialDAO.criarCliente(CPF, SENHA);
    }

    @Test
    void doisSaquesConcorrentesAcimaDoLimiteSomadoDevemPersistirUmSo() throws Exception {
        BigDecimal valor = new BigDecimal("1200.00");
        CountDownLatch saquesValidados = new CountDownLatch(2);
        doAnswer(invocacao -> {
            saquesValidados.countDown();
            assertTrue(saquesValidados.await(10, TimeUnit.SECONDS));
            return invocacao.callRealMethod();
        }).when(contaDAO).movimentarComTransacao(any(), anyList());

        Callable<RuntimeException> sacar = () -> {
            try {
                contaService.sacar(CPF, valor);
                return null;
            } catch (RuntimeException falha) {
                return falha;
            }
        };

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Future<RuntimeException>> tarefas = List.of(executor.submit(sacar), executor.submit(sacar));
            int sucessos = 0;
            for (var tarefa : tarefas) {
                var falha = tarefa.get(15, TimeUnit.SECONDS);
                if (falha == null) {
                    sucessos++;
                } else {
                    assertInstanceOf(ConflitoConcorrenciaException.class, falha);
                }
            }
            assertEquals(1, sucessos);
        }

        var conta = contaService.buscarConta(CPF);
        assertEquals(new BigDecimal("3800.00"), conta.getSaldo());
        assertEquals(valor, conta.getValorSaquesHoje());
        assertEquals(1, conta.getHistorico().size());
        assertEquals(TipoTransacao.SAQUE, conta.getHistorico().getFirst().getTipo());
        assertEquals(valor, conta.getHistorico().getFirst().getValor());

        assertThrows(SaldoInsuficienteException.class, () -> contaService.sacar(CPF, valor));
        var contaAposNovaTentativa = contaService.buscarConta(CPF);
        assertEquals(conta.getSaldo(), contaAposNovaTentativa.getSaldo());
        assertEquals(1, contaAposNovaTentativa.getHistorico().size());
    }
}
