package br.com.estudo.servidor;

/**
 * Representa a resposta devolvida pelo Servidor Backend (Kronos)
 * ao Servidor Gateway (Aurora).
 * Formato serializado em uma linha: id|status|detalhe|tempoMs|threadAtendente
 */
public class ServerResponse {

	private final String requestId;
	private final String status;
	private final String detalhe;
	private final long tempoProcessamentoMs;
	private final String threadAtendente;

	public ServerResponse(String requestId, String status, String detalhe, long tempoProcessamentoMs,
			String threadAtendente) {
		this.requestId = requestId;
		this.status = status;
		this.detalhe = detalhe;
		this.tempoProcessamentoMs = tempoProcessamentoMs;
		this.threadAtendente = threadAtendente;
	}

	public String getRequestId() {
		return requestId;
	}

	public String getStatus() {
		return status;
	}

	public String getDetalhe() {
		return detalhe;
	}

	public long getTempoProcessamentoMs() {
		return tempoProcessamentoMs;
	}

	public String getThreadAtendente() {
		return threadAtendente;
	}

	public String toWireFormat() {
		return requestId + "|" + status + "|" + sanitizar(detalhe) + "|" + tempoProcessamentoMs + "|"
				+ sanitizar(threadAtendente);
	}

	public static ServerResponse fromWireFormat(String linha) {
		if (linha == null || linha.trim().isEmpty()) {
			throw new IllegalArgumentException("Resposta vazia recebida do servidor remoto.");
		}
		String[] partes = linha.split("\\|", 5);
		if (partes.length < 5) {
			throw new IllegalArgumentException("Formato invalido de resposta: " + linha);
		}
		long tempoMs = Long.parseLong(partes[3]);
		return new ServerResponse(partes[0], partes[1], partes[2], tempoMs, partes[4]);
	}

	private static String sanitizar(String valor) {
		if (valor == null) {
			return "";
		}
		return valor.replace("|", "_").replace("\r", "").replace("\n", "");
	}

	@Override
	public String toString() {
		return String.format("Resposta[id=%s, status=%s, tempo=%dms, atendente=%s, detalhe='%s']",
				requestId, status, tempoProcessamentoMs, threadAtendente, detalhe);
	}
}
