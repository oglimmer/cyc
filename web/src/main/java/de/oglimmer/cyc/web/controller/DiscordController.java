package de.oglimmer.cyc.web.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.json.JSONObject;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import de.oglimmer.cyc.dao.UserDao;
import de.oglimmer.cyc.dao.couchdb.CouchDbUtil;
import de.oglimmer.cyc.dao.couchdb.UserCouchDb;
import de.oglimmer.cyc.model.User;
import de.oglimmer.cyc.util.DefaultCode;
import de.oglimmer.cyc.web.WebContainerProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** Login with Discord (OAuth2). Discord calls back to /DiscordUserDoor.action. */
@Controller
public class DiscordController {

	private static final String AUTHORIZE_URL = "https://discord.com/oauth2/authorize";
	private static final String TOKEN_URL = "https://discord.com/api/oauth2/token";
	private static final String USERS_ME_URL = "https://discord.com/api/users/@me";

	// shortcut: states live in memory, so a login started right before a pod restart fails once; fine for 1 replica
	private static final Set<String> STATES = ConcurrentHashMap.newKeySet();
	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserDao userDao = new UserCouchDb(CouchDbUtil.INSTANCE.getDatabase());
	private final OkHttpClient client = new OkHttpClient();

	private static String redirectUrl() {
		return "https://" + WebContainerProperties.INSTANCE.getHttpsDomain() + "/DiscordUserDoor.action";
	}

	@GetMapping("/DiscordLogin.action")
	public String login() {
		byte[] bytes = new byte[16];
		RANDOM.nextBytes(bytes);
		String state = HexFormat.of().formatHex(bytes);
		STATES.add(state);
		return "redirect:" + AUTHORIZE_URL + "?response_type=code"
				+ "&client_id=" + WebContainerProperties.INSTANCE.getDiscordClientId()
				+ "&scope=identify"
				+ "&state=" + state
				+ "&redirect_uri=" + URLEncoder.encode(redirectUrl(), StandardCharsets.UTF_8)
				+ "&prompt=none";
	}

	@GetMapping("/DiscordUserDoor.action")
	public String callback(@RequestParam(defaultValue = "") String code, @RequestParam(defaultValue = "") String state,
			HttpServletRequest req) throws IOException {
		if (!STATES.remove(state)) {
			return "redirect:Landing.action";
		}
		JSONObject discordUser = userData(accessToken(code));
		String userId = createUserOrLogin(discordUser);
		HttpSession old = req.getSession(false);
		if (old != null) {
			old.invalidate();
		}
		req.getSession(true).setAttribute("userid", userId);
		return "redirect:Portal.action";
	}

	private String accessToken(String code) throws IOException {
		FormBody body = new FormBody.Builder()
				.add("client_id", WebContainerProperties.INSTANCE.getDiscordClientId())
				.add("client_secret", WebContainerProperties.INSTANCE.getDiscordSecret())
				.add("grant_type", "authorization_code")
				.add("code", code)
				.add("redirect_uri", redirectUrl())
				.build();
		try (Response response = client.newCall(new Request.Builder().url(TOKEN_URL).post(body).build()).execute()) {
			return new JSONObject(response.body().string()).getString("access_token");
		}
	}

	private JSONObject userData(String accessToken) throws IOException {
		Request request = new Request.Builder().url(USERS_ME_URL).addHeader("Authorization", "Bearer " + accessToken)
				.build();
		try (Response response = client.newCall(request).execute()) {
			return new JSONObject(response.body().string());
		}
	}

	private String createUserOrLogin(JSONObject discordUser) {
		String discordId = discordUser.getString("id");
		List<User> userList = userDao.findByDiscordUserId(discordId);
		if (userList.size() == 1) {
			User user = userList.get(0);
			user.setLastLoginDate(new Date());
			userDao.update(user);
			return user.getId();
		}
		String name = discordUser.getString("username") + "#" + discordUser.optString("discriminator", "0");
		String fakeEmail = (name + "@discord.fake").toLowerCase();
		List<User> users = userDao.findByEmail(fakeEmail);
		if (users.size() == 1) {
			User userFromDb = users.get(0);
			userFromDb.setDiscordId(discordId);
			userDao.update(userFromDb);
			return userFromDb.getId();
		}
		User newUser = new User(name, discordId, fakeEmail, false);
		newUser.setMainJavaScript(DefaultCode.INSTANCE.getDefaultCode());
		newUser.setCreatedDate(new Date());
		userDao.add(newUser);
		return newUser.getId();
	}
}
