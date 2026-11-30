package br.com.estudo.servidor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * Thread do Servidor Gateway (Aurora) que envia uma requisicao a outro servidor
 * (Kronos Core) via TCP Socket e aguarda a resposta.
 *
 * Estende {@link Thread} explicitamente para que quem a inicia possa:
 * - Executar varias requisicoes em paralelo usando {@code start()};
 * - Aguardar a conclusao usando {@code join()} ou {@code join(timeoutMs)};
 * - Consultar o resultado via {@link #getResposta()} apos o termino da thread.
 */
public class RemoteRequestThread extends Thread {

	private final String host;
	private final int porta;
	private final ServerRequest request;
	private final int socketTimeoutMs;

	private volatile Socket activeSocket;
	private volatile ServerResponse resposta;
	private volatile String erro;
	private volatile boolean cancelada = false;

	public RemoteRequestThread(String host, int porta, ServerRequest request, int socketTimeoutMs) {
		super("Aurora-Req-" + request.getId());
		this.host = host;
		this.porta = porta;
		this.request = request;
		this.socketTimeoutMs = socketTimeoutMs;
	}

	@Override
	public void run() {
		LogUtil.log("GATEWAY-REQ", "Iniciando envio de " + request.getId() + " (" + request.getOperacao() + ") -> "
				+ host + ":" + porta);

		Socket socket = new Socket();
		this.activeSocket = socket;

		try {
			socket.connect(new InetSocketAddress(host, porta), socketTimeoutMs);
			socket.setSoTimeout(socketTimeoutMs);

			PrintWriter writer = new PrintWriter(
					new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
			BufferedReader reader = new BufferedReader(
					new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

			writer.println(request.toWireFormat());
			LogUtil.log("GATEWAY-REQ", "Requisicao " + request.getId() + " enviada. Aguardando resposta...");

			String linhaResposta = reader.readLine();
			if (linhaResposta == null) {
				this.erro = "Servidor remoto encerrou a conexao sem enviar resposta.";
				LogUtil.log("GATEWAY-REQ", "Falha em " + request.getId() + ": " + this.erro);
				return;
			}

			this.resposta = ServerResponse.fromWireFormat(linhaResposta);
			LogUtil.log("GATEWAY-REQ", "Resposta recebida para " + request.getId() + ": " + this.resposta);

		} catch (SocketTimeoutException e) {
			this.erro = "Timeout de socket apos " + socketTimeoutMs + "ms.";
			LogUtil.log("GATEWAY-REQ", "Timeout em " + request.getId() + ": " + this.erro);
		} catch (IOException e) {
			if (cancelada || isInterrupted()) {
				this.erro = "Requisicao cancelada por exceder SLA do Gateway.";
				LogUtil.log("GATEWAY-REQ", request.getId() + " abortada por cancelamento/interrupcao.");
			} else {
				this.erro = "Erro de comunicacao: " + e.getMessage();
				LogUtil.log("GATEWAY-REQ", "Erro em " + request.getId() + ": " + this.erro);
			}
		} finally {
			fecharSocketSilenciosamente(socket);
			this.activeSocket = null;
		}
	}

	/**
	 * Cancela a requisicao em andamento.
	 * Em sockets bloqueantes classicos (java.net.Socket), Thread.interrupt() sozinho nao
	 * desbloqueia readLine(); por isso tambem fechamos o socket para acordar a thread imediatamente.
	 */
	public void cancelar() {
		this.cancelada = true;
		this.interrupt();
		fecharSocketSilenciosamente(this.activeSocket);
	}

	private void fecharSocketSilenciosamente(Socket socket) {
		if (socket != null && !socket.isClosed()) {
			try {
				socket.close();
			} catch (IOException ignored) {
			}
		}
	}

	public ServerRequest getRequest() {
		return request;
	}

	public ServerResponse getResposta() {
		return resposta;
	}

	public String getErro() {
		return erro;
	}

	public boolean isSucesso() {
		return resposta != null && erro == null;
	}
}
