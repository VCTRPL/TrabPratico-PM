package br.pucminas.hospital.exception;

/** Horário já ocupado pelo profissional, pelo paciente ou pela sala cirúrgica. */
public class AtendimentoIndisponivelException extends ConflitoException {

    public AtendimentoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
