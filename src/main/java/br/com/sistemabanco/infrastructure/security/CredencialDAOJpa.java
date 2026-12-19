package br.com.sistemabanco.infrastructure.security;

import br.com.sistemabanco.domain.exception.ContaNaoEncontradaException;
import br.com.sistemabanco.domain.repository.CredencialDAO;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class CredencialDAOJpa implements CredencialDAO {

    private final UsuarioJpaRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final ConfirmacaoDeSenha confirmacaoDeSenha;

    public CredencialDAOJpa(UsuarioJpaRepository usuarioRepository, PasswordEncoder passwordEncoder,
                            ConfirmacaoDeSenha confirmacaoDeSenha) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.confirmacaoDeSenha = confirmacaoDeSenha;
    }

    @Override
    @Transactional
    public void criarCliente(String cpf, String senha) {
        usuarioRepository.save(
                new UsuarioEntity(cpf, passwordEncoder.encode(senha), Papel.CLIENTE, cpf)
        );
    }

    @Override
    @Transactional
    public void alterarSenha(String cpf, String senhaAtual, String novaSenha) {
        UsuarioEntity cliente = buscarClienteParaConfirmacao(cpf, senhaAtual);
        cliente.atualizarSenhaHash(passwordEncoder.encode(novaSenha));
    }

    @Override
    @Transactional
    public void confirmarERemoverCliente(String cpf, String senhaAtual) {
        usuarioRepository.delete(buscarClienteParaConfirmacao(cpf, senhaAtual));
    }

    private UsuarioEntity buscarClienteParaConfirmacao(String cpf, String senhaAtual) {
        UsuarioEntity cliente = usuarioRepository.findByLoginAndPapel(cpf, Papel.CLIENTE)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta ativa não encontrada."));
        confirmacaoDeSenha.exigir(cliente, senhaAtual);
        return cliente;
    }
}
