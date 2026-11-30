package br.com.estudo.servidor;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Utilitario de log sincronizado para exibir mensagens de multiplas threads
 * sem misturar texto no console, destacando hora, nome e ID da thread atual.
 */
public final class LogUtil {

	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
	private static final Object LOCK = new Object();

	private LogUtil() {
	}

	public static void log(String componente, String mensagem) {
		Thread atual = Thread.currentThread();
		String hora = LocalTime.now().format(TIME_FORMAT);
		String linha = String.format("[%s] [%-11s] [Thread: %-22s | id=%2d] %s",
				hora, componente, atual.getName(), atual.getId(), mensagem);

		synchronized (LOCK) {
			System.out.println(linha);
		}
	}

	public static void titulo(String texto) {
		synchronized (LOCK) {
			System.out.println();
			System.out.println("====================================================================================");
			System.out.println(" " + texto);
			System.out.println("====================================================================================");
		}
	}
}
