package transport;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

import common.Config;

/**
 * Gestão do transporte TCP de cliente, conecta e envia byte[] com framing [len][data].
 */
public class TCPClient {

    private final InetSocketAddress mothershipAddr;
    private Socket socket;
    private DataOutputStream output;
    private DataInputStream input;
    private volatile boolean connected = false;

    public TCPClient(InetSocketAddress mothershipAddr) {
        this.mothershipAddr = mothershipAddr;
    }

    public void connect() throws IOException {
        if (connected) return;

        socket = new Socket();
        socket.connect(mothershipAddr, Config.TCP_CONNECT_TIMEOUT_MS);
        socket.setTcpNoDelay(true);
        socket.setKeepAlive(true);

        output = new DataOutputStream(socket.getOutputStream());
        input = new DataInputStream(socket.getInputStream());

        connected = true;
        System.out.println("[TCPClient] Connected to " + mothershipAddr);
    }

    public void send(byte[] data) throws IOException {
        if (!connected) {
            throw new IOException("Not connected");
        }
        synchronized (output) {
            output.writeInt(data.length);
            output.write(data);
            output.flush();
        }
    }

    public void closeConnection() {
        connected = false;
        try { if (input != null) input.close(); } catch (IOException ignored) {}
        try { if (output != null) output.close(); } catch (IOException ignored) {}
        try { if (socket != null && !socket.isClosed()) socket.close(); } catch (IOException ignored) {}
    }

    public boolean isConnected() {
        return connected;
    }
}