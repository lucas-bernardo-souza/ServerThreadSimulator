package br.com.estudo.servidor;

import java.util.ArrayList;
import java.util.List;

/**
 * Servidor A (Aurora Gateway Server), tambem implementado como uma subclasse de {@link Thread}.
 *
 * Simula um servidor orquestrador que recebe demandas de missao espacial, precisa consultar
 * o Servidor B (Kronos Core) em diferentes cenarios de concorrencia e aguarda as respostas
 * usando {@link RemoteRequestThread}.
 */
public class GatewayServerThread extends Thread {

	private final String backendHost;
	private final int backendPort;

	public GatewayServerThread(String backendHost, int backendPort) {
		super("Aurora-Gateway");
		this.backendHost = backendHost;
		this.backendPort = backendPort;
	}

	@Override
	public void run() {
		LogUtil.log("GATEWAY", "Aurora Gateway iniciado. Conectando ao Kronos Core em "
				+ backendHost + ":" + backendPort);

		try {
			executarCenario1CicloDeVidaESincrona();
			executarCenario2ParalelismoFanOut();
			executarCenario3TimeoutEInterrupcao();
			executarCenario4TratamentoDeErroRemoto();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			LogUtil.log("GATEWAY", "Aurora Gateway interrompido durante execucao.");
		}

		LogUtil.log("GATEWAY", "Aurora Gateway finalizou todos os cenarios de simulacao.");
	}

	/**
	 * Cenario 1: Cria uma thread estendendo Thread, observa os estados NEW -> RUNNABLE -> TERMINATED
	 * e usa join() para aguardar a resposta antes de prosseguir.
	 */
	private void executarCenario1CicloDeVidaESincrona() throws InterruptedException {
		LogUtil.titulo("CENARIO 1: Ciclo de vida da Thread e requisicao sincrona com join()");

		ServerRequest req = new ServerRequest("REQ-01", "AUTORIZACAO_LANCAMENTO", "Missao-Artemis-BR");
		RemoteRequestThread worker = new RemoteRequestThread(backendHost, backendPort, req, 3000);

		LogUtil.log("GATEWAY", "Estado antes de start(): " + worker.getState());
		worker.start();
		LogUtil.log("GATEWAY", "Estado logo apos start(): " + worker.getState());

		// O Gateway bloqueia aqui ate a thread RemoteRequestThread terminar de receber a resposta.
		worker.join();
		LogUtil.log("GATEWAY", "Estado apos join(): " + worker.getState());

		exibirResultado(worker);
	}

	/**
	 * Cenario 2: Fan-out paralelo.
	 * Dispara 3 requisicoes ao mesmo tempo para o outro servidor.
	 * Sem threads paralelas, 350ms + 650ms + 950ms = ~1950ms.
	 * Com threads em paralelo + join(), o tempo total fica proximo ao da requisicao mais lenta (~950ms).
	 */
	private void executarCenario2ParalelismoFanOut() throws InterruptedException {
		LogUtil.titulo("CENARIO 2: Fan-out paralelo (3 requisicoes simultaneas ao outro servidor)");

		List<RemoteRequestThread> lote = new ArrayList<RemoteRequestThread>();
		lote.add(new RemoteRequestThread(backendHost, backendPort,
				new ServerRequest("REQ-02", "TELEMETRIA", "Modulo-Orion"), 3000));
		lote.add(new RemoteRequestThread(backendHost, backendPort,
				new ServerRequest("REQ-03", "COMBUSTIVEL", "Estagio-Principal"), 3000));
		lote.add(new RemoteRequestThread(backendHost, backendPort,
				new ServerRequest("REQ-04", "ROTA_POUSO", "Base-Alcantara"), 3000));

		long inicioParalelo = System.currentTimeMillis();

		// Primeiro iniciamos TODAS as threads com start() para rodarem concorrentemente.
		for (RemoteRequestThread thread : lote) {
			thread.start();
		}

		// So depois chamamos join() em cada uma para aguardar todas as respostas.
		for (RemoteRequestThread thread : lote) {
			thread.join();
		}

		long tempoTotalReal = System.currentTimeMillis() - inicioParalelo;
		long somaIndividual = 0L;
		for (RemoteRequestThread thread : lote) {
			exibirResultado(thread);
			if (thread.getResposta() != null) {
				somaIndividual += thread.getResposta().getTempoProcessamentoMs();
			}
		}

		LogUtil.log("GATEWAY", String.format(
				"Resumo do paralelismo: soma sequencial seria ~%dms | tempo real em paralelo = %dms.",
				somaIndividual, tempoTotalReal));
	}

	/**
	 * Cenario 3: Controle de SLA com join(timeoutMs), isAlive() e cancelamento/interrupcao.
	 * Impede que o Gateway fique travado para sempre se o outro servidor demorar demais.
	 */
	private void executarCenario3TimeoutEInterrupcao() throws InterruptedException {
		LogUtil.titulo("CENARIO 3: Timeout com join(1000ms), isAlive() e cancelamento controlado");

		ServerRequest reqLenta = new ServerRequest("REQ-05", "VARREDURA_PROFUNDA", "Setor-Andromeda");
		RemoteRequestThread workerLento = new RemoteRequestThread(backendHost, backendPort, reqLenta, 5000);

		workerLento.start();

		long slaMs = 1000L;
		LogUtil.log("GATEWAY", "Aguardando resposta por no maximo " + slaMs + "ms (SLA)...");
		workerLento.join(slaMs);

		if (workerLento.isAlive()) {
			LogUtil.log("GATEWAY", "SLA estourado! Thread ainda esta viva (" + workerLento.getState()
					+ "). Cancelando requisicao...");
			workerLento.cancelar();
			workerLento.join(1000L);
			LogUtil.log("GATEWAY", "Estado final apos cancelamento: " + workerLento.getState());
		}

		exibirResultado(workerLento);
	}

	/**
	 * Cenario 4: Mostra que o servidor continua saudavel apos um timeout e lida com erro de negocio.
	 */
	private void executarCenario4TratamentoDeErroRemoto() throws InterruptedException {
		LogUtil.titulo("CENARIO 4: Requisicao com operacao invalida retornando erro do outro servidor");

		ServerRequest reqInvalida = new ServerRequest("REQ-06", "HIPERESPACO_WARP", "Nave-01");
		RemoteRequestThread worker = new RemoteRequestThread(backendHost, backendPort, reqInvalida, 3000);

		worker.start();
		worker.join();

		exibirResultado(worker);
	}

	private void exibirResultado(RemoteRequestThread worker) {
		if (worker.isSucesso()) {
			LogUtil.log("GATEWAY", "Consolidado " + worker.getRequest().getId() + " -> " + worker.getResposta());
		} else {
			LogUtil.log("GATEWAY", "Falha consolidada em " + worker.getRequest().getId()
					+ " -> " + worker.getErro());
		}
	}
}
