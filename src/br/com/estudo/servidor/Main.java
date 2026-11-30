package br.com.estudo.servidor;

/**
 * Ponto de entrada da simulacao em Java 11.
 *
 * Sobe dois servidores independentes na mesma JVM (cada um estendendo {@link Thread})
 * comunicando-se via TCP Socket em localhost:
 * 1) {@link BackendServerThread} (Kronos Core): escuta conexoes e cria uma thread por requisicao.
 * 2) {@link GatewayServerThread} (Aurora Gateway): envia requisicoes ao Kronos usando
 *    {@link RemoteRequestThread} e aguarda as respostas.
 */
public class Main {

	public static void main(String[] args) {
		LogUtil.titulo("INICIALIZANDO SIMULACAO DE SERVIDORES COM THREADS (JAVA 11)");
		LogUtil.log("MAIN", "Versao da JVM em execucao: " + System.getProperty("java.version"));

		// Porta 0 pede ao sistema operacional uma porta TCP livre automaticamente.
		BackendServerThread kronosBackend = new BackendServerThread(0);
		kronosBackend.start();

		try {
			kronosBackend.aguardarInicializacao();

			if (kronosBackend.getPortaReal() <= 0) {
				LogUtil.log("MAIN", "Nao foi possivel iniciar o servidor backend.");
				return;
			}

			GatewayServerThread auroraGateway = new GatewayServerThread("127.0.0.1", kronosBackend.getPortaReal());
			auroraGateway.start();

			// A thread main aguarda todo o fluxo do Servidor Gateway terminar.
			auroraGateway.join();

			LogUtil.titulo("ENCERRANDO SERVIDORES");
			kronosBackend.encerrar();
			kronosBackend.join(2000L);

			LogUtil.log("MAIN", "Simulacao finalizada com sucesso. Requisicoes concluidas no backend: "
					+ kronosBackend.getTotalProcessadas());

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			LogUtil.log("MAIN", "Thread principal interrompida.");
			kronosBackend.encerrar();
		}
	}
}
