package transport;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import common.Config;

/**
 * Servidor TCP genérico com framing [int length][length bytes].
 * Thread-Safe com shutdown correto.
 */
public class TCPServer {

    private ServerSocket serverSocket;
    private final Map<Integer, ClientConnection> connections = new ConcurrentHashMap<>();
    private final ExecutorService executorService;
    private Thread acceptThread;
    private volatile boolean running = false;
    private final MessageHandler handler;
    private final AtomicInteger nextConnectionId = new AtomicInteger(1);

    public interface MessageHandler {
        void onConnectionOpened(int connectionId, InetSocketAddress address);
        void onMessageReceived(int connectionId, byte[] data, InetSocketAddress address);
        void onConnectionClosed(int connectionId, InetSocketAddress address);
    }

    private static class ClientConnection {
        final int id;
        final Socket socket;
        final DataInputStream input;
        final DataOutputStream output;
        final InetSocketAddress address;
        volatile boolean active;

        ClientConnection(int id, Socket socket) throws IOException {
            this.id = id;
            this.socket = socket;
            this.input = new DataInputStream(socket.getInputStream());
            this.output = new DataOutputStream(socket.getOutputStream());
            this.address = new InetSocketAddress(socket.getInetAddress(), socket.getPort());
            this.active = true;
        }

        void close() {
            active = false;
            try { input.close(); } catch (IOException ignored) {}
            try { output.close(); } catch (IOException ignored) {}
            try { if (!socket.isClosed()) socket.close(); } catch (IOException ignored) {}
        }
    }

    public TCPServer(MessageHandler handler) {
        this.handler = handler;
        this.executorService = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        });
    }

    public void start(int port) throws IOException {
        serverSocket = new ServerSocket(port);
        serverSocket.setSoTimeout(Config.TCP_ACCEPT_TIMEOUT_MS);
        running = true;

        acceptThread = new Thread(this::acceptConnections, "TCPServer-Accept-" + port);
        acceptThread.setDaemon(true);
        acceptThread.start();

        System.out.println("[TCPServer] Started on port " + port);
    }

    private void acceptConnections() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();

                clientSocket.setTcpNoDelay(true);
                clientSocket.setKeepAlive(true);
                clientSocket.setSoTimeout(Config.TCP_READ_TIMEOUT_MS);

                int connectionId = nextConnectionId.getAndIncrement();
                ClientConnection conn = new ClientConnection(connectionId, clientSocket);
                connections.put(connectionId, conn);

                System.out.println("[TCPServer] New connection " + connectionId +
                        " from " + conn.address);

                handler.onConnectionOpened(connectionId, conn.address);

                executorService.submit(() -> handleConnection(conn));

            } catch (SocketTimeoutException e) {
                // timeout normal
            } catch (IOException e) {
                if (running) {
                    System.err.println("[TCPServer] Error accepting connection: " + e.getMessage());
                }
            }
        }
    }

    private void handleConnection(ClientConnection conn) {
        try {
            while (running && conn.active) {
                try {
                    int length = conn.input.readInt();

                    if (length <= 0 || length > Config.TCP_MAX_MESSAGE_SIZE) {
                        System.err.println("[TCPServer] Invalid message length from connection "
                                + conn.id + ": " + length);
                        break;
                    }

                    byte[] data = new byte[length];
                    conn.input.readFully(data);

                    handler.onMessageReceived(conn.id, data, conn.address);

                } catch (SocketTimeoutException e) {
                    continue;
                } catch (IOException e) {
                    System.err.println("[TCPServer] IO error on connection " +
                            conn.id + ": " + e.getMessage());
                    break;
                }
            }
        } finally {
            closeConnection(conn.id);
        }
    }

    public void send(int connectionId, byte[] data) throws IOException {
        ClientConnection conn = connections.get(connectionId);
        if (conn == null || !conn.active) {
            throw new IOException("Connection " + connectionId + " is not active");
        }

        synchronized (conn.output) {
            conn.output.writeInt(data.length);
            conn.output.write(data);
            conn.output.flush();
        }
    }

    public void closeConnection(int connectionId) {
        ClientConnection conn = connections.remove(connectionId);
        if (conn != null) {
            conn.close();
            handler.onConnectionClosed(connectionId, conn.address);
            System.out.println("[TCPServer] Connection " + connectionId + " closed");
        }
    }

    /**
     * Shutdown thread-safe - copia lista antes de iterar
     */
    public void shutdown() {
        running = false;

        // Copiar IDs para evitar ConcurrentModificationException
        List<Integer> connectionIds = new ArrayList<>(connections.keySet());
        for (Integer connId : connectionIds) {
            closeConnection(connId);
        }

        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
                System.out.println("[TCPServer] Server socket closed");
            } catch (IOException e) {
                System.err.println("[TCPServer] Error closing server: " + e.getMessage());
            }
        }

        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }

        if (acceptThread != null) {
            try {
                acceptThread.join(Config.THREAD_JOIN_TIMEOUT_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}