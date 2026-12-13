package de.oglimmer.cyc.web.controller;

import java.text.DateFormat;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import org.apache.commons.lang.RandomStringUtils;
import org.apache.commons.lang.StringEscapeUtils;
import org.ektorp.DocumentNotFoundException;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.google.common.html.HtmlEscapers;

import de.oglimmer.cyc.dao.UserDao;
import de.oglimmer.cyc.dao.couchdb.CouchDbUtil;
import de.oglimmer.cyc.dao.couchdb.UserCouchDb;
import de.oglimmer.cyc.model.User;
import de.oglimmer.cyc.util.DefaultCode;
import de.oglimmer.cyc.web.CycWebApplication;
import de.oglimmer.cyc.web.WebContainerProperties;
import de.oglimmer.cyc.web.util.EmailService;
import de.oglimmer.cyc.web.winner.WinnerHistoryCalculation;
import de.oglimmer.cyc.web.winner.WinnerResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/** Login, registration, password reset and profile. A form's submit button name picks the action, like in Stripes. */
@Controller
public class AccountController {

	private static final String EMAIL_PATTERN = "(?i)^[_a-z0-9-]+(\\.[_a-z0-9-]+)*@[a-z0-9-]+(\\.[a-z0-9-]+)*(\\.[a-z]{2,4})$";

	private final UserDao userDao = new UserCouchDb(CouchDbUtil.INSTANCE.getDatabase());

	private static boolean systemDisabled() {
		return WebContainerProperties.INSTANCE.getSystemDisabledDate().before(new Date());
	}

	private static boolean empty(String s) {
		return s == null || s.isEmpty();
	}

	private static void login(HttpServletRequest req, String userId) {
		// new session id on login, against session fixation
		HttpSession old = req.getSession(false);
		if (old != null) {
			old.invalidate();
		}
		req.getSession(true).setAttribute("userid", userId);
	}

	// ---- landing page with the login form

	@GetMapping("/Landing.action")
	public String landing(HttpServletRequest req, Model model) {
		if (CycWebApplication.userId(req) != null) {
			return "redirect:Portal.action";
		}
		return landingView(model, null, List.of());
	}

	private String landingView(Model model, String email, List<String> errors) {
		WinnerResult result = WinnerHistoryCalculation.INSTANCE.calc();
		model.addAttribute("threeDayWinner", result.getThreeDayWinner());
		model.addAttribute("threeDayWinnerTimeRange", result.getThreeDayWinnerTimeRange().toString());
		model.addAttribute("discordClientId", WebContainerProperties.INSTANCE.getDiscordClientId());
		model.addAttribute("registerDisabled", systemDisabled());
		model.addAttribute("systemMessage", WebContainerProperties.INSTANCE.getSystemMessage());
		model.addAttribute("email", email);
		model.addAttribute("errors", errors);
		return "landing";
	}

	@PostMapping(value = "/Landing.action", params = "login")
	public String doLogin(@RequestParam(required = false) String email, @RequestParam(required = false) String password,
			HttpServletRequest req, Model model) {
		List<String> errors = new ArrayList<>();
		if (empty(email)) {
			errors.add("You need to specify an email");
		}
		if (empty(password)) {
			errors.add("You need to specify a password");
		}
		if (errors.isEmpty()) {
			checkLogin(email, password, req, errors);
		}
		return errors.isEmpty() ? "redirect:Portal.action" : landingView(model, email, errors);
	}

	private void checkLogin(String email, String password, HttpServletRequest req, List<String> errors) {
		HttpSession session = req.getSession(false);
		if (session != null) {
			session.removeAttribute("userid");
		}
		try {
			List<User> userList = userDao.findByEmail(HtmlEscapers.htmlEscaper().escape(email).toLowerCase());
			if (userList.size() != 1) {
				errors.add("The password is incorrect.");
				return;
			}
			User user = userList.get(0);
			if (user.getInactiveUntil() != null && new Date().before(user.getInactiveUntil())) {
				errors.add("Your account is currently locked. Please wait until "
						+ DateFormat.getDateTimeInstance().format(user.getInactiveUntil()) + " UTC");
			}
			if (!user.isEmailConfirmed()) {
				errors.add("Your account is not confirmed. Check your email inbox and click the confirmation link. "
						+ "If we should re-send the link, <a href=\"Resend.action?email="
						+ HtmlEscapers.htmlEscaper().escape(user.getEmail()) + "\">click here</a>.");
			}
			if (!passwordMatches(user, password)) {
				errors.add("The password is incorrect.");
			}
			if (errors.isEmpty()) {
				login(req, user.getId());
				user.setLastLoginDate(new Date());
				user.setFailedLogins(0);
			} else {
				user.setFailedLogins(user.getFailedLogins() + 1);
				if (user.getFailedLogins() > 5) {
					Calendar cal = Calendar.getInstance();
					cal.add(Calendar.MINUTE, 1);
					user.setInactiveUntil(cal.getTime());
				}
			}
			userDao.update(user);
		} catch (DocumentNotFoundException e) {
			errors.add("The password is incorrect.");
		}
	}

	private static boolean passwordMatches(User user, String password) {
		// Discord users have no password hash
		return user != null && user.getPassword() != null && user.getPassword().startsWith("$2")
				&& BCrypt.checkpw(password, user.getPassword());
	}

	@PostMapping(value = "/Landing.action", params = "forgot")
	public String forgot() {
		return "redirect:PasswordForgotten.action";
	}

	@PostMapping(value = "/Landing.action", params = "register")
	public String toRegister() {
		return "redirect:Register.action";
	}

	// ---- registration

	@GetMapping("/Register.action")
	public String register(Model model) {
		return registerView(model, null, null, List.of());
	}

	private String registerView(Model model, String username, String email, List<String> errors) {
		model.addAttribute("username", username);
		model.addAttribute("email", email);
		model.addAttribute("errors", errors);
		model.addAttribute("addressPageOwner", WebContainerProperties.INSTANCE.getAddressPageOwner());
		return "register";
	}

	@PostMapping(value = "/Register.action", params = "cancel")
	public String registerCancel() {
		return "redirect:Landing.action";
	}

	@PostMapping(value = "/Register.action", params = "register")
	public String doRegister(@RequestParam(required = false) String username,
			@RequestParam(required = false) String password, @RequestParam(required = false) String password2,
			@RequestParam(required = false) String email, @RequestParam(required = false) String agreetermsandconditions,
			HttpServletRequest req, Model model) {
		if (systemDisabled()) {
			return "redirect:Landing.action";
		}
		List<String> errors = new ArrayList<>();
		if (empty(username)) {
			errors.add("You need to specify an username");
		}
		if (empty(password)) {
			errors.add("You need to specify a password");
		}
		if (empty(password2)) {
			errors.add("You need to specify a password verification");
		}
		if (empty(email)) {
			errors.add("You need to specify an email");
		}
		if (agreetermsandconditions == null) {
			errors.add("Du musst die Datenschutzbestimmungen akzeptieren");
		}
		if (errors.isEmpty()) {
			if (!password.equals(password2)) {
				errors.add("The confirmation password doesn't match the password.");
			}
			if (!email.matches(EMAIL_PATTERN)) {
				errors.add("The email address isn't valid.");
			}
			if (!userDao.findByUsername(username).isEmpty()) {
				errors.add("The username is already in use.");
			}
			if (!userDao.findByEmail(email).isEmpty()) {
				errors.add("The email address is already registered. Please use 'I forgot my passwort' to reset your password.");
			}
		}
		if (!errors.isEmpty()) {
			return registerView(model, username, email, errors);
		}
		User user = new User(HtmlEscapers.htmlEscaper().escape(username), BCrypt.hashpw(password, BCrypt.gensalt()),
				email);
		user.setMainJavaScript(DefaultCode.INSTANCE.getDefaultCode());
		user.setCreatedDate(new Date());
		user.setLastLoginDate(new Date());
		if (WebContainerProperties.INSTANCE.isEmailVerificationEnabled()) {
			user.setActive(false);
			user.setEmailConfirmed(false);
			userDao.add(user);
			EmailService.INSTANCE.sendNewAccount(user.getEmail(), user.getId(), user.getUsername());
			EmailService.INSTANCE.informAdminRegister(user.getUsername(), user.getEmail());
			model.addAttribute("email", user.getEmail());
			return "registerPost";
		}
		user.setActive(true);
		user.setEmailConfirmed(true);
		userDao.add(user);
		login(req, user.getId());
		return "redirect:Portal.action";
	}

	@GetMapping("/RegisterConfirm.action")
	public String registerConfirm(@RequestParam(required = false) String confirmId, HttpServletRequest req) {
		if (systemDisabled()) {
			return "redirect:Landing.action";
		}
		User user = null;
		try {
			if (!empty(confirmId)) {
				user = userDao.get(confirmId);
			}
		} catch (DocumentNotFoundException e) {
			// the confirmId doesn't exist at all
		}
		if (user == null || user.isEmailConfirmed()
				|| user.getCreatedDate().toInstant().isBefore(Instant.now().minus(48, ChronoUnit.HOURS))) {
			return "registerConfirm";
		}
		user.setActive(true);
		user.setEmailConfirmed(true);
		user.setLastLoginDate(new Date());
		userDao.update(user);
		login(req, user.getId());
		EmailService.INSTANCE.informAdminConfirm(user.getUsername(), user.getEmail());
		return "redirect:Portal.action";
	}

	@GetMapping("/Resend.action")
	public String resend(@RequestParam(defaultValue = "") String email, Model model) {
		if (systemDisabled()) {
			return "redirect:Landing.action";
		}
		for (User user : userDao.findByEmail(email)) {
			user.setCreatedDate(new Date());
			userDao.update(user);
			EmailService.INSTANCE.sendNewAccount(user.getEmail(), user.getId(), user.getUsername());
		}
		model.addAttribute("email", email);
		return "registerPost";
	}

	// ---- password reset

	@GetMapping("/PasswordForgotten.action")
	public String passwordForgotten(Model model) {
		model.addAttribute("errors", List.of());
		return "passwordForgotten";
	}

	@PostMapping(value = "/PasswordForgotten.action", params = "sendPassword")
	public String sendPassword(@RequestParam(required = false) String email, Model model) {
		if (empty(email) || !email.matches(EMAIL_PATTERN)) {
			model.addAttribute("errors",
					List.of(empty(email) ? "You need to specify an email" : "The email address isn't valid."));
			model.addAttribute("email", email);
			return "passwordForgotten";
		}
		for (User user : userDao.findByEmail(email.toLowerCase())) {
			String newPass = RandomStringUtils.random(36, true, true);
			user.setPassword(BCrypt.hashpw(newPass, BCrypt.gensalt()));
			userDao.update(user);
			EmailService.INSTANCE.sendPasswordReset(user.getEmail(), newPass);
		}
		return "redirect:Landing.action";
	}

	// ---- profile (login required, see CycWebApplication)

	@GetMapping("/EditProfile.action")
	public String editProfile(HttpServletRequest req, Model model) {
		User user = userDao.get(CycWebApplication.userId(req));
		return profileView(model, StringEscapeUtils.unescapeHtml(user.getUsername()), user.getEmail(), List.of());
	}

	private static String profileView(Model model, String username, String email, List<String> errors) {
		model.addAttribute("username", username);
		model.addAttribute("email", email);
		model.addAttribute("errors", errors);
		return "editProfile";
	}

	@PostMapping(value = "/EditProfile.action", params = "cancel")
	public String profileCancel() {
		return "redirect:Portal.action";
	}

	@PostMapping(value = "/EditProfile.action", params = "change")
	public String changeProfile(@RequestParam(required = false) String passwordOld,
			@RequestParam(required = false) String passwordNew, @RequestParam(required = false) String password2,
			@RequestParam(required = false) String email, @RequestParam(required = false) String username,
			HttpServletRequest req, Model model) {
		User user = userDao.get(CycWebApplication.userId(req));
		List<String> errors = new ArrayList<>();
		if (empty(passwordOld)) {
			errors.add("You need to specify your old password");
		}
		if (empty(email)) {
			errors.add("You need to specify an email");
		}
		if (empty(username)) {
			errors.add("You need to specify an username");
		}
		if (errors.isEmpty()) {
			if (!passwordMatches(user, passwordOld)) {
				errors.add("The password is incorrect.");
			}
			if (!empty(passwordNew) && !passwordNew.equals(password2)) {
				errors.add("The confirmation password doesn't match the password.");
			}
			if (!email.matches(EMAIL_PATTERN)) {
				errors.add("The email address isn't valid.");
			}
			List<User> byName = userDao.findByUsername(username);
			if (!byName.isEmpty() && !byName.get(0).getId().equals(user.getId())) {
				errors.add("The username is already in use.");
			}
			List<User> byEmail = userDao.findByEmail(email);
			if (!byEmail.isEmpty() && !byEmail.get(0).getId().equals(user.getId())) {
				errors.add("The email address is already registered. Please use 'I forgot my passwort' to reset your password.");
			}
		}
		if (!errors.isEmpty()) {
			return profileView(model, username, email, errors);
		}
		if (!empty(passwordNew)) {
			user.setPassword(BCrypt.hashpw(passwordNew, BCrypt.gensalt()));
		}
		user.setEmail(email);
		if (!systemDisabled()) {
			user.setUsername(HtmlEscapers.htmlEscaper().escape(username));
		}
		userDao.update(user);
		return "redirect:Portal.action";
	}
}
