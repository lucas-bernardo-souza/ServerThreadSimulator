package br.com.estudo.servidor;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Servidor B (Kronos Core Server), implementado como uma subclasse de {@link Thread}.
 *
 * Responsabilidade: abrir um {@link ServerSocket} TCP, aceitar conexoes de outros servidores
 * e delegar cada conexao para uma nova {@link BackendRequestHandlerThread}.
 */
public class BackendServerThread extends Thread {

	private final int portaSolicitada;
	private final AtomicInteger sequenciaWorkers = new AtomicInteger(0);
	private final AtomicInteger totalProcessadas = new AtomicInteger(0);
	private final AtomicInteger conexoesAtivas = new AtomicInteger(0);
	private final Set<BackendRequestHandlerThread> workersAtivos = ConcurrentHashMap.newKeySet();
	private final Object lockInicializacao = new Object();

	private volatile boolean executando = true;
	private volatile boolean pronto = false;
	private volatile int portaReal = -1;
	private volatile ServerSocket serverSocket;

	public BackendServerThread(int portaSolicitada) {
		super("Kronos-Acceptor");
		this.portaSolicitada = portaSolicitada;
	}

	/**
	 * Aguarda ate que o ServerSocket esteja aberto e pronto para receber conexoes.
	 * Demonstra sincronizacao classica entre threads com synchronized + wait/notifyAll.
	 */
	public void aguardarInicializacao() throws InterruptedException {
		synchronized (lockInicializacao) {
			while (!pronto && isAlive()) {
				lockInicializacao.wait();
			}
		}
	}

	public int getPortaReal() {
		return portaReal;
	}

	public int getTotalProcessadas() {
		return totalProcessadas.get();
	}

	@Override
	public void run() {
		try (ServerSocket ss = new ServerSocket(portaSolicitada)) {
			this.serverSocket = ss;
			this.portaReal = ss.getLocalPort();

			synchronized (lockInicializacao) {
				this.pronto = true;
				lockInicializacao.notifyAll();
			}

			LogUtil.log("BACKEND", "Kronos Core Server online na porta TCP " + portaReal + ". Aguardando conexoes...");

			while (executando && !isInterrupted()) {
				try {
					Socket conexao = ss.accept();
					int numero = sequenciaWorkers.incrementAndGet();
					BackendRequestHandlerThread worker = new BackendRequestHandlerThread(
							numero, conexao, totalProcessadas, conexoesAtivas, workersAtivos);
					workersAtivos.add(worker);
					worker.start();
				} catch (SocketException e) {
					if (!executando) {
						LogUtil.log("BACKEND", "Socket do servidor fechado para encerramento gracioso.");
					} else {
						LogUtil.log("BACKEND", "Erro de socket ao aceitar conexao: " + e.getMessage());
					}
					break;
				}
			}
		} catch (IOException e) {
			LogUtil.log("BACKEND", "Falha fatal ao iniciar Kronos Core Server: " + e.getMessage());
			synchronized (lockInicializacao) {
				this.pronto = true;
				lockInicializacao.notifyAll();
			}
		}

		for (BackendRequestHandlerThread worker : workersAtivos) {
			try {
				worker.join(500L);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				break;
			}
		}

		LogUtil.log("BACKEND", "Kronos Core Server encerrado. Total de requisicoes concluidas: " + totalProcessadas.get());
	}

	/**
	 * Encerra o servidor de forma limpa: sinaliza parada, interrompe a thread
	 * aceitadora, fecha o ServerSocket para desbloquear {@code accept()} e
	 * interrompe eventuais workers ainda em andamento.
	 */
	public void encerrar() {
		this.executando = false;
		this.interrupt();
		ServerSocket ss = this.serverSocket;
		if (ss != null && !ss.isClosed()) {
			try {
				ss.close();
			} catch (IOException e) {
				LogUtil.log("BACKEND", "Erro ao fechar ServerSocket: " + e.getMessage());
			}
		}
		for (BackendRequestHandlerThread worker : workersAtivos) {
			worker.interrupt();
		}
	}
}
