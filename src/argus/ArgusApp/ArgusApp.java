package argus.ArgusApp;

import java.net.URI;
import java.net.http.*;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.handlers.HandlerUtil;

import argus.core.SharedContext;
import argus.config.ConfigLoader;
import argus.core.ArgusVisionLauncher;
import argus.core.CommandSocketClient;
import argus.core.EventManager;
import argus.core.JsonText;
import argus.core.NameRules;
import argus.core.SessionHandoff;

import org.eclipse.jface.dialogs.InputDialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Display;

public class ArgusApp extends AbstractHandler {

	// ativar duas vezes no mesmo Eclipse duplicava os eventos e a sessão
	private static volatile boolean monitoring;

	@Override
	public Object execute(ExecutionEvent event) throws ExecutionException {
		IWorkbenchWindow window = HandlerUtil.getActiveWorkbenchWindowChecked(event);
		Shell shell = window.getShell();
		Display display = shell.getDisplay();

		if (monitoring) {
			MessageDialog.openInformation(shell, "Argus",
					"O monitoramento já está ativo. Para entrar com outro nome ou prova, feche e abra o Eclipse.");
			return null;
		}

		// --- 1. COLETAR DADOS DO ALUNO ---
		String studentName = showLoginDialog(shell, "Identificação do Aluno", "Insira seu nome ou matrícula:", "Anonimo");
		if (studentName == null) { MessageDialog.openInformation(shell, "Argus", "Inicialização cancelada."); return null;}

		String examName = showLoginDialog(shell, "Identificação da Prova", "Insira o nome do exame/projeto:", "Teste");
		if(examName == null) { MessageDialog.openInformation(shell, "Argus", "Inicialização cancelada."); return null;}
		
		// 2. SALVAR GLOBALMENTE PARA TODO O SISTEMA ---
		SharedContext.init(studentName, examName);

		// 3 Registrar sessão no servidor
		HttpClient client = HttpClient.newHttpClient();
		String json = String.format(
			"{\"student\":\"%s\",\"exam\":\"%s\"}",
		    JsonText.escape(SharedContext.student()),
		    JsonText.escape(SharedContext.exam())
		);

		HttpRequest request = ConfigLoader.withClientKey(HttpRequest.newBuilder()
			    .uri(URI.create(ConfigLoader.getSessionUrl()))
			    .header("Content-Type", "application/json")
			    .timeout(java.time.Duration.ofSeconds(90)) // hospedagem que demora a "acordar"
			    .POST(HttpRequest.BodyPublishers.ofString(json)))
			    .build();

		client.sendAsync(request,HttpResponse.BodyHandlers.ofString()
		).thenAccept(response -> {
		    if(response.statusCode() != 200) {
		    	System.err.println("[Argus] Erro no servidor: " + response.statusCode());
		    	display.asyncExec(() -> {
		    		String msg = response.statusCode() == 403
		    				? "O professor encerrou a sua prova. Peça a liberação para entrar novamente."
		    				: response.statusCode() == 409
		    				? "Esta prova já foi encerrada pelo professor e não aceita mais novas sessões."
		    				: response.statusCode() == 400
		    				? "Nome do aluno ou da prova inválido. " + NameRules.MESSAGE
		    				: response.statusCode() == 401
		    				? "O servidor recusou este computador (chave de acesso ausente ou inválida). Avise o professor."
		    				: "Não foi possível registrar a sessão no servidor (HTTP " + response.statusCode() + ").";
		    		MessageDialog.openError(shell, "Argus", msg);
		    	});
	            return;
		    }
		    String body = response.body();
	        System.out.println("[Argus] Resposta: " + body);
			System.out.println("[Argus] Sessão registrada");

		        try {
		        String session = body
		                .split("\"session\":\"")[1]
		                .split("\"")[0];
		        SharedContext.setSession(session);
		        System.out.println("[Argus] SESSION DEFINIDA: " + session);
		        SessionHandoff.write(studentName, examName, session);
		        } catch(Exception e) {
		        	System.err.println("[Argus] Falha parse SESSION");
		            System.err.println(body);
		            e.printStackTrace();
		            return;
		        }
		        display.asyncExec(() -> {
		            try {
		                EventManager manager = new EventManager(display, shell);
		                manager.startListener();
                monitoring = true;

		                CommandSocketClient socket = new CommandSocketClient(manager);
		                socket.connect();

		                // Último passo do fluxo: o ArgusVision só faz sentido depois que
		                // a sessão já está registrada e o plugin está monitorando.
		                ArgusVisionLauncher.launch(studentName);

		                MessageDialog.openInformation(
		                    shell,
		                    "Argus",
		                    "Monitoramento ativado para: " + studentName
		                );
		            } catch (Exception e) {
		                e.printStackTrace();
		            }
		        });
		}).exceptionally(ex -> {
		    System.err.println("[Argus] Falha ao registrar sessão: " + ex.getMessage());
		    display.asyncExec(() -> MessageDialog.openError(shell, "Argus",
		    		"Não foi possível conectar ao servidor, avise o professor."));
		    return null;
		});
	    return null;
	}

	// Método auxiliar para exibir o diálogo de input
	private String showLoginDialog(Shell shell, String title, String message, String defaultValue) {
		InputDialog dialog = new InputDialog(shell, title, message, defaultValue,
				// vazio é aceito (vira o valor padrão); o resto precisa ser um nome válido
				text -> text.trim().isEmpty() || NameRules.isValid(text) ? null : NameRules.MESSAGE);

		// Se o usuário clicar OK
		if (dialog.open() == InputDialog.OK) {
			String value = dialog.getValue();
			// Retorna o valor, ou o padrão se estiver vazio
			return (value == null || value.trim().isEmpty()) ? defaultValue : value.trim();
		}
		return null;
	}
}
