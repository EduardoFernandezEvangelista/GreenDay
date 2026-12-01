package br.com.senai.greenday.exception;

/**
 * Representa o erro de domínio usado quando um recurso solicitado não existe ou não pertence ao usuário.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String mensagem) {
        super(mensagem);
    }
}
