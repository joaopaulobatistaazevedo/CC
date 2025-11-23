// package transport;

// import java.io.DataInputStream;
// import java.io.DataOutputStream;
// import java.io.IOException;
// import java.net.InetSocketAddress;
// import java.net.ServerSocket;
// import java.net.Socket;
// import java.net.SocketTimeoutException;
// import java.nio.ByteBuffer;
// import java.util.Map;
// import java.util.concurrent.ConcurrentHashMap;

// import common.MessageFormat;
// import common.MessageFormat.Message;
// import common.payloads.Payload;
// import common.payloads.TelemetryPayload;

// /**
//  * Implementação TCP do Transport (especialmente para telemetria)
//  * Mantém conexões persistentes com cada rover
//  */
// public class TcpTransport implements Transport {
    
//     private ServerSocket serverSocket;
//     private final Map<InetSocketAddress, Socket> connections = new ConcurrentHashMap<>();
//     private final Map<InetSocketAddress, DataInputStream> inputStreams = new ConcurrentHashMap<>();
//     private final Map<InetSocketAddress, DataOutputStream> outputStreams = new ConcurrentHashMap<>();
//     private Thread acceptThread;
//     private volatile boolean running = false;
    
//     @Override
//     public void init(int localPort) throws IOException {
//         serverSocket = new ServerSocket(localPort);
//         serverSocket.setSoTimeout(1000); // Timeout para accept() não bloquear forever
//         running = true;
        
//         // Thread para aceitar novas conexões
//         acceptThread = new Thread(this::acceptConnections, "TCP-Accept");
//         acceptThread.setDaemon(true);
//         acceptThread.start();
        
//         System.out.println("[TCP Transport] Servidor iniciado na porta " + localPort);
//     }
    
//     /**
//      * Thread que aceita novas conexões TCP
//      */
//     private void acceptConnections() {
//         while (running) {
//             try {
//                 Socket clientSocket = serverSocket.accept();
//                 InetSocketAddress clientAddr = new InetSocketAddress(
//                     clientSocket.getInetAddress(),
//                     clientSocket.getPort()
//                 );
                
//                 // Configurar socket
//                 clientSocket.setTcpNoDelay(true); // Desativar Nagle para baixa latência
//                 clientSocket.setKeepAlive(true);
                
//                 // Armazenar conexão e streams
//                 connections.put(clientAddr, clientSocket);
//                 inputStreams.put(clientAddr, new DataInputStream(clientSocket.getInputStream()));
//                 outputStreams.put(clientAddr, new DataOutputStream(clientSocket.getOutputStream()));
                
//                 System.out.println("[TCP Transport] Nova conexão aceite de " + clientAddr);
                
//             } catch (SocketTimeoutException e) {
//                 // Normal - timeout do accept() para verificar flag running
//             } catch (IOException e) {
//                 if (running) {
//                     System.err.println("[TCP Transport] Erro ao aceitar conexão: " + e.getMessage());
//                 }
//             }
//         }
//     }
    
//     @Override
//     public void send(Message<? extends Payload> msg, InetSocketAddress dest) throws IOException {
//         DataOutputStream out = outputStreams.get(dest);
        
//         if (out == null) {
//             // Tentar estabelecer conexão se ainda não existe
//             connect(dest);
//             out = outputStreams.get(dest);
            
//             if (out == null) {
//                 throw new IOException("Não foi possível estabelecer conexão TCP com " + dest);
//             }
//         }
        
//         try {
//             byte[] data = msg.serialize();
            
//             // Enviar tamanho primeiro (protocolo de framing)
//             out.writeInt(data.length);
//             // Enviar dados
//             out.write(data);
//             out.flush();
            
//         } catch (IOException e) {
//             // Conexão pode ter caído - remover e lançar exceção
//             closeConnection(dest);
//             throw e;
//         }
//     }
    
//     /**
//      * Estabelece conexão TCP com destino (usado pelo lado cliente - rover)
//      */
//     private void connect(InetSocketAddress dest) throws IOException {
//         if (connections.containsKey(dest)) {
//             return; // Já conectado
//         }
        
//         Socket socket = new Socket();
//         socket.connect(dest, 5000); // 5 segundos timeout
//         socket.setTcpNoDelay(true);
//         socket.setKeepAlive(true);
        
//         connections.put(dest, socket);
//         inputStreams.put(dest, new DataInputStream(socket.getInputStream()));
//         outputStreams.put(dest, new DataOutputStream(socket.getOutputStream()));
        
//         System.out.println("[TCP Transport] Conectado a " + dest);
//     }
    
//     @Override
//     public ReceivedMessage receive(int timeoutMs) throws IOException {
//         if (!running) {
//             return null;
//         }
        
//         long startTime = System.currentTimeMillis();
        
//         // Iterar sobre todas as conexões e verificar se há dados
//         for (Map.Entry<InetSocketAddress, DataInputStream> entry : inputStreams.entrySet()) {
//             InetSocketAddress sender = entry.getKey();
//             DataInputStream in = entry.getValue();
            
//             try {
//                 Socket socket = connections.get(sender);
//                 if (socket == null || socket.isClosed()) {
//                     continue;
//                 }
                
//                 // Verificar se há dados disponíveis
//                 if (in.available() > 0) {
//                     // Ler tamanho da mensagem
//                     int length = in.readInt();
                    
//                     if (length <= 0 || length > 10000) {
//                         System.err.println("[TCP Transport] Tamanho de mensagem inválido: " + length);
//                         closeConnection(sender);
//                         continue;
//                     }
                    
//                     // Ler dados da mensagem
//                     byte[] data = new byte[length];
//                     in.readFully(data);
                    
//                     // Deserializar mensagem
//                     ByteBuffer bb = ByteBuffer.wrap(data);
//                     byte typeByte = bb.get();
                    
//                     if (typeByte < 0 || typeByte >= MessageFormat.MessageType.values().length) {
//                         throw new IOException("Tipo inválido: " + typeByte);
//                     }
                    
//                     MessageFormat.MessageType type = MessageFormat.MessageType.values()[typeByte];
//                     Payload payload = createPayload(type);
                    
//                     Message<Payload> msg = new Message<>();
//                     msg.type = type;
//                     msg.deserialize(bb, payload);
                    
//                     return new ReceivedMessage(msg, sender);
//                 }
                
//             } catch (IOException e) {
//                 System.err.println("[TCP Transport] Erro ao ler de " + sender + ": " + e.getMessage());
//                 closeConnection(sender);
//             }
            
//             // Verificar timeout
//             if (timeoutMs >= 0 && (System.currentTimeMillis() - startTime) >= timeoutMs) {
//                 return null;
//             }
//         }
        
//         // Pequeno sleep para não consumir 100% CPU
//         try {
//             Thread.sleep(10);
//         } catch (InterruptedException e) {
//             Thread.currentThread().interrupt();
//         }
        
//         return null;
//     }
    
//     /**
//      * Fecha conexão com um endereço específico
//      */
//     private void closeConnection(InetSocketAddress addr) {
//         try {
//             DataInputStream in = inputStreams.remove(addr);
//             if (in != null) in.close();
            
//             DataOutputStream out = outputStreams.remove(addr);
//             if (out != null) out.close();
            
//             Socket socket = connections.remove(addr);
//             if (socket != null && !socket.isClosed()) {
//                 socket.close();
//             }
            
//             System.out.println("[TCP Transport] Conexão fechada com " + addr);
//         } catch (IOException e) {
//             System.err.println("[TCP Transport] Erro ao fechar conexão: " + e.getMessage());
//         }
//     }
    
//     @Override
//     public void close() {
//         running = false;
        
//         // Fechar todas as conexões
//         for (InetSocketAddress addr : connections.keySet()) {
//             closeConnection(addr);
//         }
        
//         // Fechar server socket
//         if (serverSocket != null && !serverSocket.isClosed()) {
//             try {
//                 serverSocket.close();
//                 System.out.println("[TCP Transport] Server socket fechado");
//             } catch (IOException e) {
//                 System.err.println("[TCP Transport] Erro ao fechar server socket: " + e.getMessage());
//             }
//         }
        
//         // Aguardar thread de accept terminar
//         if (acceptThread != null) {
//             try {
//                 acceptThread.join(2000);
//             } catch (InterruptedException e) {
//                 Thread.currentThread().interrupt();
//             }
//         }
//     }
    
//     /**
//      * Cria payload apropriado para o tipo de mensagem
//      */
//     private Payload createPayload(MessageFormat.MessageType type) throws IOException {
//         if (type == MessageFormat.MessageType.MSG_TELEMETRY) {
//             return new TelemetryPayload();
//         }
//         throw new IOException("Tipo não suportado em TCP: " + type);
//     }
// }