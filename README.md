# ServerThreadSimulator (Java 11)

Projeto de estudo demonstrando o uso de threads em Java 11 **estendendo diretamente a classe `java.lang.Thread`**, simulando dois servidores reais se comunicando via sockets TCP (`ServerSocket` e `Socket`).

## Arquitetura da Simulação

```text
+-----------------------------------+           TCP Socket (localhost)           +-------------------------------------+
|   Aurora Gateway (Servidor A)     | -----------------------------------------> |    Kronos Core (Servidor B)         |
|   GatewayServerThread             |                                            |    BackendServerThread              |
|   (extends Thread)                | <----------------------------------------- |    (extends Thread)                 |
+-----------------------------------+                                            +-------------------------------------+
         |                                                                                  |
         | instancia e chama start()                                                        | accept() -> start()
         v                                                                                  v
+-----------------------------------+                                            +-------------------------------------+
|   RemoteRequestThread             |                                            |   BackendRequestHandlerThread       |
|   (extends Thread)                |                                            |   (extends Thread)                  |
|   Envia requisicao e aguarda      |                                            |   Processa uma conexao por worker   |
+-----------------------------------+                                            +-------------------------------------+
```

## O que cada classe ensina

- `BackendServerThread`: servidor TCP que escuta conexões e cria uma nova `BackendRequestHandlerThread` para cada requisição recebida (*Thread-per-Connection*). Também demonstra sincronização de inicialização com `synchronized`, `wait()` e `notifyAll()`.
- `BackendRequestHandlerThread`: worker que processa uma requisição em paralelo, usa `AtomicInteger` para contadores thread-safe e trata `InterruptedException` restaurando o flag de interrupção.
- `RemoteRequestThread`: thread criada pelo servidor cliente/orquestrador para enviar uma requisição ao outro servidor e aguardar a resposta bloqueada em I/O, oferecendo `cancelar()` com `interrupt()` + fechamento do socket.
- `GatewayServerThread`: executa 4 cenários didáticos:
  1. **Ciclo de vida e chamada síncrona**: mostra `NEW` -> `RUNNABLE` -> `TERMINATED` e o bloqueio com `join()`.
  2. **Fan-out paralelo**: dispara 3 threads simultâneas com `start()` e só depois chama `join()`, provando a redução do tempo total.
  3. **Timeout e cancelamento**: usa `join(1000)`, `isAlive()` e `cancelar()` para não travar o servidor quando o backend demora além do SLA.
  4. **Tratamento de erro remoto**: envia uma operação desconhecida e recebe o erro estruturado do outro servidor.

## Como abrir no Eclipse

1. No Eclipse, vá em **File -> Open Projects from File System...** (ou **Import -> Existing Projects into Workspace**).
2. Selecione `C:\Users\Bernardo\eclipse-workspace\ServerThreadSimulator`.
3. Caso o Eclipse ainda não tenha o JDK 11 cadastrado, vá em **Window -> Preferences -> Java -> Installed JREs**, adicione o JDK 11 (`C:\Users\Bernardo\AppData\Local\mise\installs\java\temurin-11`) e execute `Main.java`.
