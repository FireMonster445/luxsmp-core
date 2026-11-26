import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Minimal RCON client used to verify the dev server's commands. Not shipped in the mod jar. */
public final class RconClient {
	public static void main(String[] args) throws Exception {
		if (args.length < 2) {
			System.err.println("usage: RconClient <password> <command...>");
			System.exit(2);
		}
		String password = args[0];
		String command = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));

		try (Socket socket = new Socket("127.0.0.1", 25575)) {
			socket.setSoTimeout(5000);
			DataOutputStream out = new DataOutputStream(socket.getOutputStream());
			DataInputStream in = new DataInputStream(socket.getInputStream());

			send(out, 1, 3, password);
			String auth = read(in);
			if (auth == null) {
				throw new IllegalStateException("RCON authentication failed");
			}

			send(out, 2, 2, command);
			String response = read(in);
			System.out.println(response == null ? "" : response);
		}
	}

	private static void send(DataOutputStream out, int id, int type, String body) throws Exception {
		byte[] payload = body.getBytes(StandardCharsets.UTF_8);
		// Minecraft's RCON framing is little-endian. Send the whole packet in one write:
		// the server treats each socket read as a complete packet.
		ByteBuffer packet = ByteBuffer.allocate(14 + payload.length).order(ByteOrder.LITTLE_ENDIAN);
		packet.putInt(10 + payload.length);
		packet.putInt(id);
		packet.putInt(type);
		packet.put(payload);
		packet.put((byte) 0);
		packet.put((byte) 0);
		out.write(packet.array());
		out.flush();
	}

	private static String read(DataInputStream in) throws Exception {
		int length = Integer.reverseBytes(in.readInt());
		if (length < 10) {
			return null;
		}
		byte[] data = new byte[length];
		in.readFully(data);
		ByteBuffer buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
		int id = buffer.getInt();
		buffer.getInt();
		if (id == -1) {
			return null;
		}
		byte[] text = new byte[length - 10];
		buffer.get(text);
		return new String(text, StandardCharsets.UTF_8);
	}
}
