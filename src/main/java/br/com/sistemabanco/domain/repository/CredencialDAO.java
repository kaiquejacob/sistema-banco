package br.com.sistemabanco.domain.repository;

public interface CredencialDAO {

    void criarCliente(String cpf, String senha);

    void alterarSenha(String cpf, String senhaAtual, String novaSenha);

    void confirmarERemoverCliente(String cpf, String senhaAtual);
}
