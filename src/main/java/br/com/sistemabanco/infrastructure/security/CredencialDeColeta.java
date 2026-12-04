package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.domain.util.LimiteSenhaBcrypt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class CredencialDeColeta {

    static final String LOGIN = "prometheus";
    static final String PAPEL = "COLETA_METRICAS";

    private final String senhaHash;

    public CredencialDeColeta(
            @Value("${seguranca.prometheus-password-file:}") String arquivo, PasswordEncoder encoder
    ) throws IOException {
        if (arquivo.isBlank()) {
            senhaHash = null;
            return;
        }

        String senha = Files.readString(Path.of(arquivo)).strip();
        if (senha.isEmpty() || senha.lines().count() != 1) {
            throw new IllegalArgumentException("O arquivo da credencial do Prometheus deve conter uma senha em uma única linha.");
        }
        LimiteSenhaBcrypt.validar(senha);
        senhaHash = encoder.encode(senha);
    }

    UserDetails carregar() {
        if (senhaHash == null) {
            throw new UsernameNotFoundException("Usuário não encontrado.");
        }
        // O Spring apaga as credenciais do principal após autenticar. Cada consulta recebe uma instância própria.
        return User.withUsername(LOGIN).password(senhaHash).roles(PAPEL).build();
    }
}
