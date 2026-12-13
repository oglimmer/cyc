package de.oglimmer.cyc.web;

import java.util.Optional;
import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.info.BuildProperties;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import de.oglimmer.cyc.dao.couchdb.CouchDbUtil;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@SpringBootApplication
@EnableScheduling
@ControllerAdvice
public class CycWebApplication implements WebMvcConfigurer {

	/** shown on the portal page */
	private static final String API_VERSION = "1.0.7";

	private final String version;

	public CycWebApplication(Optional<BuildProperties> build) {
		version = build.map(b -> "V" + b.getVersion() + " build " + b.getTime()).orElse("");
	}

	public static void main(String[] args) {
		// all dates on the pages are UTC, as the pages say
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		SpringApplication.run(CycWebApplication.class, args);
	}

	public static String userId(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		return session == null ? null : (String) session.getAttribute("userid");
	}

	@ModelAttribute
	public void common(Model model) {
		model.addAttribute("longVersion", version);
		model.addAttribute("apiVersion", API_VERSION);
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new HandlerInterceptor() {
			@Override
			public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler)
					throws Exception {
				if (userId(req) != null) {
					return true;
				}
				resp.sendRedirect("Landing.action");
				return false;
			}
		}).addPathPatterns("/Portal.action", "/EditProfile.action");
	}

	@PreDestroy
	public void shutdown() {
		CouchDbUtil.INSTANCE.shutdown();
		WebContainerProperties.INSTANCE.shutdown();
		de.oglimmer.cyc.web.util.EmailService.INSTANCE.shutdown();
	}
}
