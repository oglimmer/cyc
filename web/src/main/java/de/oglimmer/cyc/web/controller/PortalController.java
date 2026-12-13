package de.oglimmer.cyc.web.controller;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import de.oglimmer.cyc.dao.UserDao;
import de.oglimmer.cyc.dao.couchdb.CouchDbUtil;
import de.oglimmer.cyc.dao.couchdb.UserCouchDb;
import de.oglimmer.cyc.model.User;
import de.oglimmer.cyc.web.CycWebApplication;
import de.oglimmer.cyc.web.GameExecutor;
import de.oglimmer.cyc.web.GameScheduler;
import de.oglimmer.cyc.web.WebContainerProperties;
import de.oglimmer.cyc.web.winner.WinnerHistoryCalculation;
import de.oglimmer.cyc.web.winner.WinnerResult;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/** The player's page: code editor, check runs, global run status. Login required, see CycWebApplication. */
@Slf4j
@Controller
@RequestMapping("/Portal.action")
public class PortalController {

	private final UserDao userDao = new UserCouchDb(CouchDbUtil.INSTANCE.getDatabase());

	private User user(HttpServletRequest req) {
		return userDao.get(CycWebApplication.userId(req));
	}

	private static Map<String, Object> globalRunStatus() {
		WinnerResult result = WinnerHistoryCalculation.INSTANCE.calc();
		Map<String, Object> status = new LinkedHashMap<>();
		status.put("nextRun", java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d, HH:mm 'UTC'", java.util.Locale.US)
				.format(GameScheduler.getNextRun().toInstant().atZone(java.time.ZoneOffset.UTC)));
		status.put("lastWinner", result.getLastWinner());
		status.put("threeDayWinner", result.getThreeDayWinner());
		status.put("threeDayWinnerTimeRange", result.getThreeDayWinnerTimeRange().toString());
		status.put("nextRunEpoch", GameScheduler.getNextRun().getTime());
		status.put("places", result.getPlaces());
		status.put("runCount", result.getGameWinnersList().size());
		status.put("lastGame", result.getGameWinnersList().isEmpty() ? null : result.getGameWinnersList().get(0));
		return status;
	}

	@GetMapping
	public String show(HttpServletRequest req, Model model) {
		User user = user(req);
		model.addAllAttributes(globalRunStatus());
		model.addAttribute("company", user.getMainJavaScript());
		model.addAttribute("companyName", user.getUsername());
		model.addAttribute("output", user.getLastError());
		model.addAttribute("lastRun", user.getLastPrivateRun());
		model.addAttribute("fullRun", user.getPermission() > 0);
		model.addAttribute("hasProfile", user.getDiscordId() == null || user.getDiscordId().isEmpty());
		model.addAttribute("testRun", WebContainerProperties.INSTANCE.getSystemDisabledDate().after(new Date()));
		String userAgent = String.valueOf(req.getHeader("User-Agent"));
		boolean isMobile = userAgent.matches("(?i).*(ipad|iphone|android).*");
		int lines = user.getMainJavaScript() == null ? 0 : user.getMainJavaScript().split("\r\n|\r|\n").length;
		model.addAttribute("editorHeight", isMobile ? (lines + 30) * 16 : 500);
		return "portal";
	}

	@GetMapping(params = "exit")
	public String exit(HttpServletRequest req) {
		req.getSession().invalidate();
		return "redirect:Landing.action";
	}

	@PostMapping(params = "saveRun", produces = MediaType.TEXT_PLAIN_VALUE)
	@ResponseBody
	public String saveRun(@RequestParam(defaultValue = "") String company, HttpServletRequest req) {
		if (WebContainerProperties.INSTANCE.getSystemDisabledDate().before(new Date())) {
			return "System disabled.";
		}
		User user = user(req);
		user.setMainJavaScript(company);
		user.setActive(true);
		user.setLastCodeChangeDate(new Date());
		userDao.update(user);
		try {
			return GameExecutor.INSTANCE.startTestRun(user.getId());
		} catch (Exception e) {
			log.debug("Failed to run check run", e);
			return "Internal server error";
		}
	}

	@PostMapping(params = "fullRun", produces = MediaType.TEXT_PLAIN_VALUE)
	@ResponseBody
	public String fullRun(HttpServletRequest req) {
		User user = user(req);
		if (user.getPermission() <= 0) {
			log.warn("User {} has no permission to start a full run", user.getId());
			return "Not allowed";
		}
		try {
			GameExecutor.INSTANCE.startFullRun();
			return "Global run started ... wait";
		} catch (Exception e) {
			log.debug("Failed to start full run", e);
			return "Internal server error";
		}
	}

	/** The "Global runs" box as HTML, for the portal page to swap in every minute. */
	@GetMapping(params = "checkForUpdateGlobalRun")
	public String checkForUpdateGlobalRun(Model model) {
		model.addAllAttributes(globalRunStatus());
		return "globalRuns :: globalRuns";
	}

	@GetMapping(params = "checkForUpdateSaveTest")
	@ResponseBody
	public Map<String, Object> checkForUpdateSaveTest(HttpServletRequest req) {
		User user = user(req);
		Map<String, Object> json = new LinkedHashMap<>();
		json.put("lastRun", user.getLastPrivateRun() == null ? null : user.getLastPrivateRun().getTime());
		json.put("html", user.getLastError());
		return json;
	}
}
