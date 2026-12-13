package de.oglimmer.cyc.engineContainer;

import java.io.IOException;

import de.oglimmer.cyc.mbean.CycStatistics;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class GameServer {
	
	@Getter
	private static TcpHandler tcpHandler;

	private GameServer() {
		// no code here
	}

	public static void main(String[] args) {
		assert System.getProperty("cyc.home") != null;
		CycStatistics.INSTANCE.toString();
		// Java logging and GraalJS each add a shutdown hook on first use, and the hook thread keeps the class loader
		// of whoever triggered it. Trigger both here, so no hot-swapped engine class loader gets pinned forever.
		java.util.logging.LogManager.getLogManager();
		org.graalvm.polyglot.Engine.newBuilder().option("engine.WarnInterpreterOnly", "false").build().close();
		startServer();
	}

	private static void startServer() {
		tcpHandler = new TcpHandler();
		try {
			tcpHandler.runServer();
		} catch (IOException | InterruptedException e) {
			log.error("Failed to start StartEngine", e);
		} finally {
			tcpHandler.close();
		}
	}

}
