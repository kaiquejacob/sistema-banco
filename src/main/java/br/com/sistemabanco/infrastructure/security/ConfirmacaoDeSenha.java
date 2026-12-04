package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.domain.util.LimiteSenhaBcrypt;
import br.com.sistemabanco.domain.exception.SenhaConfirmacaoInvalidaException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class ConfirmacaoDeSenha {

    private final UsuarioJpaRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final ProtecaoTentativas protecao;

    public ConfirmacaoDeSenha(
            UsuarioJpaRepository usuarios, PasswordEncoder passwordEncoder, ProtecaoTentativas protecao
    ) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.protecao = protecao;
    }

    public void exigir(String login, String senha) {
        protecao.confirmar(login, () -> verificar(login, senha));
    }

    private void verificar(String login, String senha) {
        if (senha == null || senha.isBlank() || senha.length() > 64) {
            throw new IllegalArgumentException("Informe a senha atual do Sistema Banco com até 64 caracteres.");
        }

        LimiteSenhaBcrypt.validar(senha);
        UsuarioEntity cliente = usuarios.findById(login)
                .filter(usuario -> usuario.getPapel() == Papel.CLIENTE)
                .orElseThrow(SenhaConfirmacaoInvalidaException::new);
        if (!passwordEncoder.matches(senha, cliente.getSenhaHash())) {
            throw new SenhaConfirmacaoInvalidaException();
        }
    }
}
