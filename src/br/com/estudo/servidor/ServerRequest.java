package br.com.estudo.servidor;

/**
 * Representa uma requisicao enviada pelo Servidor Gateway (Aurora)
 * para o Servidor Backend (Kronos) via socket TCP.
 * Formato serializado em uma linha: id|operacao|payload
 */
public class ServerRequest {

	private final String id;
	private final String operacao;
	private final String payload;

	public ServerRequest(String id, String operacao, String payload) {
		this.id = sanitizar(id);
		this.operacao = sanitizar(operacao);
		this.payload = sanitizar(payload);
	}

	public String getId() {
		return id;
	}

	public String getOperacao() {
		return operacao;
	}

	public String getPayload() {
		return payload;
	}

	public String toWireFormat() {
		return id + "|" + operacao + "|" + payload;
	}

	public static ServerRequest fromWireFormat(String linha) {
		if (linha == null || linha.trim().isEmpty()) {
			throw new IllegalArgumentException("Requisicao vazia recebida.");
		}
		String[] partes = linha.split("\\|", 3);
		if (partes.length < 3) {
			throw new IllegalArgumentException("Formato invalido de requisicao: " + linha);
		}
		return new ServerRequest(partes[0], partes[1], partes[2]);
	}

	private static String sanitizar(String valor) {
		if (valor == null) {
			return "";
		}
		return valor.replace("|", "_").replace("\r", "").replace("\n", "");
	}

	@Override
	public String toString() {
		return "ServerRequest{id='" + id + "', operacao='" + operacao + "', payload='" + payload + "'}";
	}
}
