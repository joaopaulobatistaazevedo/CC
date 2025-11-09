package transport;

import java.io.IOException;
import java.net.InetSocketAddress;

import common.MessageFormat.Message;
import common.payloads.Payload;

/**
 * Abstração da camada de transporte
 * Equivalente ao transport.h/c em C
 */
public interface Transport {
    /**
     * Inicializa o transporte com uma porta local
     */
    void init(int localPort) throws IOException;

    /**
     * Envia uma mensagem para um destino específico
     */
    void send(Message<? extends Payload> msg, InetSocketAddress dest) throws IOException;

    /**
     * Recebe uma mensagem (bloqueante ou com timeout)
     * 
     * @param timeoutMs Timeout em milissegundos (-1 = bloqueante)
     * @return ReceivedMessage com dados e endereço do remetente, ou null se timeout
     */
    ReceivedMessage receive(int timeoutMs) throws IOException;

    /**
     * Fecha o transporte e liberta recursos
     */
    void close();

    /**
     * Classe para encapsular mensagem recebida + endereço remetente
     */
    class ReceivedMessage {
        public final Message<? extends Payload> message;
        public final InetSocketAddress sender;

        public ReceivedMessage(Message<? extends Payload> message, InetSocketAddress sender) {
            this.message = message;
            this.sender = sender;
        }
    }
}