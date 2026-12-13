package de.oglimmer.cyc.web;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.util.Date;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public enum GameExecutor {
	INSTANCE;

	public String startFullRun() throws IOException {
		return startRun("full");
	}
	
	public String startTestRun(String userId) throws IOException {
		return startRun(userId);
	}
	
	private String startRun(String userId) throws IOException {
		if (!WebContainerProperties.INSTANCE.getSystemHaltDate().after(new Date())) {
			return "";
		}
		Socket clientSocket = null;
		try {
			clientSocket = getClientSocket(userId);
			DataOutputStream outToServer = new DataOutputStream(clientSocket.getOutputStream());
			BufferedReader inFromServer = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
			String enginePassword = WebContainerProperties.INSTANCE.getEnginePassword();
			if (enginePassword != null && !enginePassword.isEmpty()) {
				outToServer.writeBytes("Authorization:" + enginePassword + ';');
			}
			outToServer.writeBytes(userId + '\n');
			return inFromServer.readLine();
		} finally {
			if (clientSocket != null) {
				try {
					clientSocket.close();
				} catch (IOException e) {
					log.debug("Failed to close to game-server", e);
				}
			}
		}
	}

	private Socket getClientSocket(String userId) throws IOException {
		return new Socket(getEngineHost(userId), getEnginePort(userId));
	}

	private String getEngineHost(String userId) {
		return "full".equalsIgnoreCase(userId) ? WebContainerProperties.INSTANCE.getFullEngineHost()
				: WebContainerProperties.INSTANCE.getTestEngineHost();
	}

	private int getEnginePort(String userId) {
		return "full".equalsIgnoreCase(userId) ? WebContainerProperties.INSTANCE.getFullEnginePort()
				: WebContainerProperties.INSTANCE.getTestEnginePort();
	}
}
