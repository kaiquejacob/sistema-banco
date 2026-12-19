package br.com.sistemabanco.presentation.controller;

import br.com.sistemabanco.application.ContaService;
import br.com.sistemabanco.infrastructure.security.ConfirmacaoDeSenha;
import br.com.sistemabanco.domain.model.ContaBancaria;
import br.com.sistemabanco.presentation.mapper.ExtratoMapper;
import br.com.sistemabanco.presentation.requests.AlterarSenhaRequest;
import br.com.sistemabanco.presentation.requests.AtualizarCadastroRequest;
import br.com.sistemabanco.presentation.requests.CriarContaRequest;
import br.com.sistemabanco.presentation.requests.EncerrarContaRequest;
import br.com.sistemabanco.presentation.requests.SaqueRequest;
import br.com.sistemabanco.presentation.requests.ValorRequest;
import br.com.sistemabanco.presentation.responses.ContaResponse;
import br.com.sistemabanco.presentation.responses.ExtratoResponse;
import br.com.sistemabanco.presentation.responses.PaginaResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;
import java.security.Principal;

@Tag(name = "Contas", description = "Cadastro, consulta e operações em contas bancárias")
@ApiResponse(responseCode = "429", ref = "#/components/responses/LimiteDeTentativas")
@RestController
@RequestMapping("/contas")
public class ContaController {

    private final ContaService contaService;
    private final ConfirmacaoDeSenha confirmacaoDeSenha;

    public ContaController(ContaService contaService, ConfirmacaoDeSenha confirmacaoDeSenha) {
        this.contaService = contaService;
        this.confirmacaoDeSenha = confirmacaoDeSenha;
    }

    // ---- Público: cadastro ----

    @SecurityRequirements
    @Operation(summary = "Cadastra uma nova conta bancária",
            description = "Cadastro público. Com saldo simulado desabilitado, informe saldoInicial igual a zero.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Conta criada",
                    headers = @Header(name = HttpHeaders.LOCATION, description = "Caminho da conta criada",
                            schema = @Schema(type = "string", example = "/contas/me"))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "CPF já cadastrado",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "422", description = "SALDO_SIMULADO_DESABILITADO para saldo inicial positivo com simulação desabilitada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "502", description = "Falha ao consultar o ViaCEP",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping
    public ResponseEntity<ContaResponse> criar(@Valid @RequestBody CriarContaRequest request) {
        ContaBancaria conta = contaService.criarConta(
                request.tipo(),
                request.titular(),
                request.saldoInicial(),
                request.cpf(),
                request.email(),
                request.cep(),
                request.senha()
        );

        return ResponseEntity.created(URI.create("/contas/me")).body(ContaResponse.de(conta));
    }

    // ---- Cliente: o CPF vem do login, nunca da URL nem do corpo ----

    @Operation(summary = "Retorna a conta do cliente autenticado")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conta encontrada"),
            @ApiResponse(responseCode = "401", description = "Credenciais ausentes ou inválidas",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a cliente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Conta não encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/me")
    public ContaResponse minhaConta(Principal principal) {
        return ContaResponse.de(contaService.buscarResumoConta(principal.getName()));
    }

    @Operation(summary = "Atualiza os dados cadastrais da conta autenticada",
            description = "Envie pelo menos um campo entre titular, email e cep. Campos omitidos conservam o valor atual.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Cadastro atualizado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou CEP inexistente",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais ausentes ou inválidas"),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a cliente"),
            @ApiResponse(responseCode = "404", description = "Conta ativa não encontrada"),
            @ApiResponse(responseCode = "409", description = "Conflito de persistência"),
            @ApiResponse(responseCode = "415", description = "O corpo deve usar application/json"),
            @ApiResponse(responseCode = "502", description = "Falha ao consultar o ViaCEP",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "503", description = "Banco indisponível")
    })
    @PatchMapping(value = "/me", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> atualizarCadastro(Principal principal, @Valid @RequestBody AtualizarCadastroRequest request) {
        contaService.atualizarCadastro(principal.getName(), request.titular(), request.email(), request.cep());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Altera a senha da conta autenticada",
            description = "Confirme a senha atual no corpo. Após a troca, atualize as credenciais em Authorize.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Senha alterada"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos"),
            @ApiResponse(responseCode = "401", description = "Credenciais ausentes ou inválidas"),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a cliente"),
            @ApiResponse(responseCode = "404", description = "Conta ativa não encontrada"),
            @ApiResponse(responseCode = "409", description = "Conflito de persistência"),
            @ApiResponse(responseCode = "415", description = "O corpo deve usar application/json"),
            @ApiResponse(responseCode = "422", description = "SENHA_CONFIRMACAO_INVALIDA",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "503", description = "Banco indisponível")
    })
    @PatchMapping(value = "/me/senha", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> alterarSenha(Principal principal, @Valid @RequestBody AlterarSenhaRequest request) {
        contaService.alterarSenha(principal.getName(), request.senhaAtual(), request.novaSenha());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Encerra a conta autenticada",
            description = "Exige saldo zero e confirmação da senha atual no corpo. "
                    + "O encerramento revoga a credencial, preserva o histórico e mantém o CPF reservado.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Conta encerrada"),
            @ApiResponse(responseCode = "400", description = "Corpo ou senha atual inválidos"),
            @ApiResponse(responseCode = "401", description = "Credenciais ausentes, inválidas ou revogadas"),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a cliente"),
            @ApiResponse(responseCode = "404", description = "Conta ativa não encontrada"),
            @ApiResponse(responseCode = "409", description = "Saldo diferente de zero ou conflito de persistência",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "415", description = "O corpo deve usar application/json"),
            @ApiResponse(responseCode = "422", description = "SENHA_CONFIRMACAO_INVALIDA",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "503", description = "Banco indisponível")
    })
    @DeleteMapping(value = "/me", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> encerrarConta(Principal principal, @Valid @RequestBody EncerrarContaRequest request) {
        contaService.encerrarConta(principal.getName(), request.senhaAtual());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Consulta o extrato do cliente autenticado", description = """
                    Sem parâmetros, retorna o histórico completo em ordem cronológica.
                    limite seleciona os lançamentos mais recentes e os devolve do mais antigo ao mais recente.
                    Enviar pagina ou tamanho ativa a paginação e exclui o uso de limite.
                    Na paginação, a ordem é decrescente por data e ID e a resposta inclui
                    pagina, tamanho, total e totalDePaginas.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Extrato encontrado"),
            @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou combinação de limite e paginação",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais ausentes ou inválidas",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a cliente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Conta não encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/me/extrato")
    public ExtratoResponse meuExtrato(
            Principal principal,
            @Parameter(description = "Recorte de lançamentos recentes. Incompatível com pagina ou tamanho.",
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100"), example = "3")
            @RequestParam(required = false) String limite,
            @Parameter(description = "Número da página, começando em zero. O padrão na paginação é 0.",
                    schema = @Schema(type = "integer", minimum = "0"), example = "0")
            @RequestParam(required = false) String pagina,
            @Parameter(description = "Lançamentos por página. O padrão na paginação é 20.",
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100"), example = "20")
            @RequestParam(required = false) String tamanho
    ) {
        String cpf = principal.getName();
        if (pagina != null || tamanho != null) {
            return extratoPaginado(cpf, limite, pagina, tamanho);
        }
        ContaBancaria conta = limite == null
                ? contaService.buscarConta(cpf)
                : contaService.buscarContaComTransacoesRecentes(cpf, Integer.parseInt(limite));
        return ExtratoMapper.de(conta);
    }

    @Operation(summary = "Deposita saldo fictício na própria conta",
            description = "Disponível na demo pública (deploy,demo) e no perfil local dev. "
                    + "No Swagger, use Authorize e informe o CPF e a senha da sua conta.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Depósito realizado"),
            @ApiResponse(responseCode = "400", description = "Valor inválido",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais ausentes ou inválidas",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a cliente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Conta não encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Conflito de persistência",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "422", description = "SALDO_SIMULADO_DESABILITADO ou operação não permitida",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping("/me/depositos")
    public ContaResponse depositar(Principal principal, @Valid @RequestBody ValorRequest request) {
        contaService.depositar(principal.getName(), request.valor());
        return ContaResponse.de(contaService.buscarConta(principal.getName()));
    }

    @Operation(summary = "Realiza um saque na conta do cliente autenticado",
            description = "Requer HTTP Basic com papel CLIENTE e a senha atual no campo senha do corpo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Saque realizado"),
            @ApiResponse(responseCode = "400", description = "Requisição inválida",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais ausentes ou inválidas",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a cliente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Conta não encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Conflito de persistência",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "422", description = "SENHA_CONFIRMACAO_INVALIDA, saldo insuficiente ou limite atingido",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping("/me/saques")
    public ContaResponse sacar(Principal principal, @Valid @RequestBody SaqueRequest request) {
        confirmacaoDeSenha.exigir(principal.getName(), request.senha());
        return ContaResponse.de(contaService.sacar(principal.getName(), request.valor()));
    }

    // ---- Admin ----

    @Operation(summary = "Lista contas ordenadas por saldo", description = "Operação exclusiva de administrador.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de contas"),
            @ApiResponse(responseCode = "401", description = "Não autenticado",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a administrador", content = @Content)
    })
    @GetMapping
    public PaginaResponse<ContaResponse> listar(
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho
    ) {
        return PaginaResponse.de(contaService.listarPorSaldo(pagina, tamanho));
    }

    @GetMapping("/admin/{cpf}")
    public ContaResponse buscar(@PathVariable String cpf) {
        return ContaResponse.de(contaService.buscarConta(cpf));
    }

    @Operation(summary = "Consulta o extrato de uma conta por CPF", description = """
                    Sem parâmetros, retorna o histórico completo em ordem cronológica.
                    O parâmetro legado limite é ignorado quando usado sozinho.
                    Enviar pagina ou tamanho ativa a paginação e exclui o uso de limite.
                    Na paginação, a ordem é decrescente por data e ID e a resposta inclui
                    pagina, tamanho, total e totalDePaginas.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Extrato encontrado"),
            @ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou combinação de limite e paginação",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais ausentes ou inválidas",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a administrador", content = @Content),
            @ApiResponse(responseCode = "404", description = "Conta não encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/admin/{cpf}/extrato")
    public ExtratoResponse extrato(
            @PathVariable String cpf,
            @Parameter(description = "Parâmetro legado ignorado sem paginação. Incompatível com pagina ou tamanho.",
                    deprecated = true)
            @RequestParam(required = false) String limite,
            @Parameter(description = "Número da página, começando em zero. O padrão na paginação é 0.",
                    schema = @Schema(type = "integer", minimum = "0"), example = "0")
            @RequestParam(required = false) String pagina,
            @Parameter(description = "Lançamentos por página. O padrão na paginação é 20.",
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100"), example = "20")
            @RequestParam(required = false) String tamanho
    ) {
        if (pagina != null || tamanho != null) {
            return extratoPaginado(cpf, limite, pagina, tamanho);
        }
        return ExtratoMapper.de(contaService.buscarConta(cpf));
    }

    private ExtratoResponse extratoPaginado(String cpf, String limite, String pagina, String tamanho) {
        if (limite != null) {
            throw new IllegalArgumentException("O limite do extrato não pode ser combinado com pagina ou tamanho.");
        }
        int numero = pagina == null ? 0 : Integer.parseInt(pagina);
        int quantidade = tamanho == null ? 20 : Integer.parseInt(tamanho);
        return ExtratoMapper.de(contaService.buscarExtratoPaginado(cpf, numero, quantidade));
    }

    @Operation(summary = "Remove uma conta", description = "Operação exclusiva de administrador.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Conta removida", content = @Content),
            @ApiResponse(responseCode = "401", description = "Não autenticado",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a administrador", content = @Content),
            @ApiResponse(responseCode = "404", description = "Conta não encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Conta possui histórico ou saldo",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    @DeleteMapping("/admin/{cpf}")
    public ResponseEntity<Void> remover(@PathVariable String cpf) {
        contaService.removerConta(cpf);
        return ResponseEntity.noContent().build();
    }
}
