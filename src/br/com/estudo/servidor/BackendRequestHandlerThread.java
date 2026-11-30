package br.com.estudo.servidor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread atendente criada pelo Servidor Backend (Kronos) para cada conexao recebida.
 *
 * Estende {@link Thread} diretamente para ilustrar o modelo classico "Thread-per-Connection":
 * enquanto esta thread processa uma requisicao (incluindo espera de I/O ou processamento),
 * a thread principal do servidor continua livre para aceitar novas conexoes.
 */
public class BackendRequestHandlerThread extends Thread {

	private final Socket clientSocket;
	private final AtomicInteger contadorProcessadas;
	private final AtomicInteger conexoesAtivas;
	private final Set<BackendRequestHandlerThread> workersAtivos;

	public BackendRequestHandlerThread(int numeroWorker, Socket clientSocket,
			AtomicInteger contadorProcessadas, AtomicInteger conexoesAtivas,
			Set<BackendRequestHandlerThread> workersAtivos) {
		super("Kronos-Worker-" + numeroWorker);
		this.clientSocket = clientSocket;
		this.contadorProcessadas = contadorProcessadas;
		this.conexoesAtivas = conexoesAtivas;
		this.workersAtivos = workersAtivos;
	}

	@Override
	public void run() {
		int ativasAgora = conexoesAtivas.incrementAndGet();
		long inicio = System.currentTimeMillis();

		try (Socket socket = this.clientSocket;
				BufferedReader reader = new BufferedReader(
						new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
				PrintWriter writer = new PrintWriter(
						new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

			String linhaBruta = reader.readLine();
			if (linhaBruta == null) {
				LogUtil.log("BACKEND-WK", "Conexao encerrada pelo cliente antes de enviar dados.");
				return;
			}

			ServerRequest request = ServerRequest.fromWireFormat(linhaBruta);
			LogUtil.log("BACKEND-WK", String.format(
					"Recebeu %s (ativas simultaneas: %d). Processando...",
					request.getId(), ativasAgora));

			ServerResponse response = processarOperacao(request, inicio);
			writer.println(response.toWireFormat());

			contadorProcessadas.incrementAndGet();
			LogUtil.log("BACKEND-WK", String.format(
					"Respondeu %s com status %s em %dms.",
					request.getId(), response.getStatus(), response.getTempoProcessamentoMs()));

		} catch (InterruptedException e) {
			// Boa pratica em Java: restaurar o status de interrupcao quando a thread e interrompida.
			Thread.currentThread().interrupt();
			LogUtil.log("BACKEND-WK", "Processamento interrompido durante espera.");
		} catch (IOException e) {
			LogUtil.log("BACKEND-WK", "Conexao fechada/falha de I/O durante atendimento: " + e.getMessage());
		} finally {
			conexoesAtivas.decrementAndGet();
			if (workersAtivos != null) {
				workersAtivos.remove(this);
			}
		}
	}

	private ServerResponse processarOperacao(ServerRequest request, long inicioMs) throws InterruptedException {
		String op = request.getOperacao();
		String status = "OK";
		String detalhe;
		long tempoSimuladoMs;

		switch (op) {
		case "TELEMETRIA":
			tempoSimuladoMs = 350L;
			Thread.sleep(tempoSimuladoMs);
			detalhe = "Sensores nominais para " + request.getPayload() + " (temp=-42C, orbita=410km)";
			break;
		case "COMBUSTIVEL":
			tempoSimuladoMs = 650L;
			Thread.sleep(tempoSimuladoMs);
			detalhe = "Reserva de propelente 94.2% aprovada para " + request.getPayload();
			break;
		case "ROTA_POUSO":
			tempoSimuladoMs = 950L;
			Thread.sleep(tempoSimuladoMs);
			detalhe = "Janela de reentrada calculada (corredor Alfa-7) para " + request.getPayload();
			break;
		case "AUTORIZACAO_LANCAMENTO":
			tempoSimuladoMs = 450L;
			Thread.sleep(tempoSimuladoMs);
			detalhe = "Checklist de seguranca aprovado para " + request.getPayload();
			break;
		case "VARREDURA_PROFUNDA":
			// Operacao propositalmente lenta para testar timeout + interrupt() no Gateway.
			tempoSimuladoMs = 3000L;
			Thread.sleep(tempoSimuladoMs);
			detalhe = "Varredura completa de radar concluida para " + request.getPayload();
			break;
		default:
			Thread.sleep(150L);
			status = "ERRO";
			detalhe = "Operacao desconhecida no Kronos Core: " + op;
			break;
		}

		long duracaoReal = System.currentTimeMillis() - inicioMs;
		return new ServerResponse(request.getId(), status, detalhe, duracaoReal, this.getName());
	}
}
