package de.oglimmer.cyc.web;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Date;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/** Starts a global (full) game every 15 minutes. Runs in every web pod: keep the web Deployment at 1 replica. */
@Slf4j
@Component
public class GameScheduler {

	private static final String CRON = "0 0/15 * * * *";

	@Scheduled(cron = CRON, zone = "UTC")
	public void startFullRun() {
		try {
			GameExecutor.INSTANCE.startFullRun();
		} catch (Exception e) {
			log.error("Failed to start the full run", e);
		}
	}

	public static Date getNextRun() {
		return Date.from(CronExpression.parse(CRON).next(ZonedDateTime.now(ZoneOffset.UTC)).toInstant());
	}
}
