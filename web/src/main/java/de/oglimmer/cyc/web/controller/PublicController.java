package de.oglimmer.cyc.web.controller;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import de.oglimmer.cyc.dao.GameRunDao;
import de.oglimmer.cyc.dao.UserDao;
import de.oglimmer.cyc.dao.couchdb.CouchDbUtil;
import de.oglimmer.cyc.dao.couchdb.GameRunCouchDb;
import de.oglimmer.cyc.dao.couchdb.UserCouchDb;
import de.oglimmer.cyc.model.GameRun;
import de.oglimmer.cyc.model.User;
import de.oglimmer.cyc.util.DefaultCode;
import de.oglimmer.cyc.web.CycWebApplication;
import de.oglimmer.cyc.web.WebContainerProperties;
import de.oglimmer.cyc.web.winner.WinnerHistoryCalculation;
import de.oglimmer.cyc.web.winner.WinnerResult;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/** Pages anybody can open. */
@Slf4j
@Controller
public class PublicController {

	private final UserDao userDao = new UserCouchDb(CouchDbUtil.INSTANCE.getDatabase());
	private final GameRunDao gameRunDao = new GameRunCouchDb(CouchDbUtil.INSTANCE.getDatabase());

	@GetMapping({ "/", "/index.jsp" })
	public String index() {
		return "redirect:Landing.action";
	}

	@GetMapping("/Faq.action")
	public String faq() {
		return "faq";
	}

	@GetMapping("/Impressum.action")
	public String impressum(Model model) {
		model.addAttribute("addressPageOwner", WebContainerProperties.INSTANCE.getAddressPageOwner());
		return "impressum";
	}

	@GetMapping("/Tutorial.action")
	public String tutorial(HttpServletRequest req, Model model) {
		model.addAttribute("loggedIn", CycWebApplication.userId(req) != null);
		return "tutorial";
	}

	@GetMapping(value = "/Tutorial.action", params = "replaceCode")
	@ResponseBody
	public String replaceCode(HttpServletRequest req) {
		String userId = CycWebApplication.userId(req);
		if (userId == null || WebContainerProperties.INSTANCE.getSystemDisabledDate().before(new Date())) {
			return "Not possible";
		}
		try {
			User user = userDao.get(userId);
			user.setMainJavaScript(DefaultCode.INSTANCE.getDefaultCode());
			user.setActive(true);
			user.setLastCodeChangeDate(new Date());
			userDao.update(user);
			return "Code successfully replaced";
		} catch (Exception e) {
			log.error("Failed to update code", e);
			return "Internal server error";
		}
	}

	@GetMapping("/RunHistory.action")
	public String runHistory(Model model) {
		WinnerResult result = WinnerHistoryCalculation.INSTANCE.calc();
		model.addAttribute("runHistory", result.getGameWinnersList());
		model.addAttribute("timeRange", result.getThreeDayWinnerTimeRange().toString());
		return "runHistory";
	}

	@GetMapping("/GameRunDetails.action")
	public String gameRunDetails(@RequestParam(required = false) String gameRunId, HttpServletRequest req,
			Model model) {
		String userId = CycWebApplication.userId(req);
		if (userId != null) {
			model.addAttribute("username", userDao.get(userId).getUsername());
		}
		GameRun gr = null;
		if (gameRunId == null || gameRunId.isEmpty()) {
			List<GameRun> latest = gameRunDao.findAllGameRun(1);
			if (!latest.isEmpty()) {
				gr = latest.get(0);
			}
		} else {
			try {
				gr = gameRunDao.get(gameRunId);
			} catch (org.ektorp.DocumentNotFoundException e) {
				// happens a lot via bots/crawlers
			}
		}
		if (gr != null) {
			gr.getResult().sortByTotalAssetsDesc();
			Map<String, Boolean> showCode = new HashMap<>();
			for (String p : userDao.findByOpenSource(gr.getParticipants())) {
				showCode.put(p, true);
			}
			model.addAttribute("result", gr.getResult());
			model.addAttribute("startTime", gr.getStartTime());
			model.addAttribute("endTime", gr.getEndTime());
			model.addAttribute("showCode", showCode);
		}
		model.addAttribute("gameRunId", gameRunId);
		return "gameRunDetails";
	}

	@GetMapping("/ShowCode.action")
	public String showCode(@RequestParam(defaultValue = "") String username,
			@RequestParam(required = false) String gameRunId, Model model) {
		List<User> userList = userDao.findByUsername(username.toLowerCase());
		if (userList.size() == 1 && userList.get(0).getOpenSource() > 0) {
			model.addAttribute("companyCode", userList.get(0).getMainJavaScript());
			model.addAttribute("companyName", userList.get(0).getUsername());
		}
		model.addAttribute("gameRunId", gameRunId);
		return "showCode";
	}
}
