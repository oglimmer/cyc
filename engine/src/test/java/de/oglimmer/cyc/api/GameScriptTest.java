package de.oglimmer.cyc.api;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.Arrays;

import org.apache.commons.io.IOUtils;
import org.junit.BeforeClass;
import org.junit.Test;

import de.oglimmer.cyc.DataBackendMemory;
import de.oglimmer.cyc.api.Constants.Mode;
import de.oglimmer.cyc.model.GameRun;
import de.oglimmer.cyc.model.User;
import de.oglimmer.cyc.util.DefaultCode;

/**
 * Runs whole (short) games with real player scripts through the JavaScript engine.
 */
public class GameScriptTest {

	@BeforeClass
	public static void init() {
		GroovyInitializer.globalInit();
	}

	private static User user(String name, String js) {
		User u = new User();
		u.setId(name);
		u.setUsername(name);
		u.setActive(true);
		u.setMainJavaScript(js);
		return u;
	}

	private static String example(String file) throws IOException {
		return IOUtils.toString(GameScriptTest.class.getResourceAsStream("/examples/" + file), "UTF-8");
	}

	private static GameRun play(User... users) throws InterruptedException {
		GameRun[] result = new GameRun[1];
		// the engine asserts it runs in a thread named TestRun* or FullRun*
		Thread t = new Thread(
				() -> result[0] = new Game(Mode.SINGLE, new DataBackendMemory()).executeGame(Arrays.asList(users)),
				"TestRun-junit");
		t.start();
		t.join();
		assertTrue("game crashed", result[0] != null);
		return result[0];
	}

	private static PlayerResult player(GameRun run, String player) {
		return run.getResult().getPlayerResults().get(player);
	}

	private static void assertNoScriptError(GameRun run, String player) {
		assertFalse(player + ": " + player(run, player).getDebug(), run.getResult().getErrors().contains(player));
		// these handlers exist in every script below and must have run without error
		assertTrue(player + " daily never ran", player(run, player).getRuntimes().containsKey("daily"));
		assertTrue(player + " foodDelivery never ran", player(run, player).getRuntimes().containsKey("foodDelivery"));
	}

	@Test
	public void existingScriptsStillRun() throws Exception {
		GameRun run = play(user("default", DefaultCode.INSTANCE.getDefaultCode()),
				user("oli", example("Company_oli.js")), user("tom", example("Company_tom.js")),
				user("example", example("company_default.js")));
		assertNoScriptError(run, "default");
		assertNoScriptError(run, "oli");
		assertNoScriptError(run, "tom");
		assertNoScriptError(run, "example");
		// out.println(String) with a getter-property and out.println(number) both work
		assertTrue(player(run, "oli").getDebug().toString().contains("my money:"));
	}

	@Test
	public void modernJavaScriptRuns() throws Exception {
		GameRun run = play(user("modern", example("Company_modern.js")));
		assertNoScriptError(run, "modern");
		String debug = player(run, "modern").getDebug().toString();
		assertTrue(debug, debug.contains("ready: kebab, kebab-extra"));
		assertTrue(debug, debug.contains("establishments: 1"));
		assertTrue("served no food: " + debug, player(run, "modern").getServedFoodUnitsTotal() > 0);
	}

	@Test
	public void v2ScriptRunsNextToV1Script() throws Exception {
		GameRun run = play(user("v2", example("Company_v2.js")), user("v1", example("Company_oli.js")));
		assertNoScriptError(run, "v2");
		assertNoScriptError(run, "v1");
		String debug = player(run, "v2").getDebug().toString();
		assertTrue(debug, debug.contains("v2 ready, month 0"));
		assertTrue(debug, debug.contains("month 1: establishments 1"));
		assertTrue("served no food: " + debug, player(run, "v2").getServedFoodUnitsTotal() > 0);
		// console.stat gave the names slots 0, 1, 2 in the order of first use
		assertTrue(player(run, "v2").getStatistics().getCustomStatisticsName(1).contains("Guests left"));
	}

	@Test
	public void defaultCodeIsV2() throws Exception {
		assertTrue(Game.V2_SCRIPT.matcher(DefaultCode.INSTANCE.getDefaultCode()).find());
	}

	@Test
	public void exportDefaultInALineCommentStaysV1() throws Exception {
		GameRun run = play(user("old", "// export default {}\ncompany.doDaily = () => out.println('v1 daily');"));
		assertFalse(player(run, "old").getDebug().toString(), run.getResult().getErrors().contains("old"));
		assertTrue(player(run, "old").getDebug().toString().contains("v1 daily"));
	}

	@Test
	public void v2TypoInConstantIsAnError() throws Exception {
		GameRun run = play(user("typo", "export default { launch() { company.menu.add('x', [Food.CHIKEN], 1); } };"));
		assertTrue(run.getResult().getErrors().contains("typo"));
		assertTrue(player(run, "typo").getDebug().toString().contains("Food.CHIKEN does not exist"));
	}

	@Test
	public void v2WithoutHookObjectIsAnError() throws Exception {
		GameRun run = play(user("noObject", "export default 42;"));
		assertTrue(run.getResult().getErrors().contains("noObject"));
		assertTrue(player(run, "noObject").getDebug().toString().contains("export default must be an object"));
	}

	@Test
	public void v2CannotImport() throws Exception {
		GameRun run = play(user("importer", "import fs from 'fs';\nexport default {};"));
		assertTrue(run.getResult().getErrors().contains("importer"));
	}

	@Test
	public void sandboxBlocksJavaAndHost() throws Exception {
		String js = "const tries = {\n" //
				+ "  javaType: () => Java.type('java.lang.System'),\n" //
				+ "  getClass: () => company.getClass(),\n" //
				+ "  classProperty: () => company['class'].forName('java.lang.System'),\n" //
				+ "  listClass: () => company.humanResources.getEmployees().getClass(),\n" //
				+ "  load: () => load('/etc/passwd'),\n" //
				+ "  polyglot: () => Polyglot.eval('js', '1'),\n" //
				+ "  privateField: () => company.game.toString(),\n" //
				+ "};\n" //
				+ "for (const [name, fn] of Object.entries(tries)) {\n" //
				+ "  let r;\n" //
				+ "  try { const v = fn(); r = v == null ? 'blocked' : 'OPEN ' + v; } catch (e) { r = 'blocked'; }\n" //
				+ "  out.println(`${name}=${r}`);\n" //
				+ "}\n" //
				+ "";
		GameRun run = play(user("hacker", js));
		String debug = player(run, "hacker").getDebug().toString();
		assertFalse(debug, run.getResult().getErrors().contains("hacker"));
		assertTrue(debug, debug.contains("javaType=blocked"));
		assertTrue(debug, debug.contains("privateField=blocked"));
		assertFalse(debug, debug.contains("OPEN"));
	}

	@Test
	public void endlessLoopMakesPlayerBankrupt() throws Exception {
		long old = ScriptSandbox.maxRuntimeMillis;
		ScriptSandbox.maxRuntimeMillis = 500;
		try {
			GameRun run = play(user("loop", "company.doDaily = () => { while (true) {} };"),
					user("fine", "company.doDaily = () => {};"));
			assertTrue(run.getResult().getErrors().contains("loop"));
			assertTrue(player(run, "loop").getDebug().toString().contains("Exceeded runtime"));
			assertTrue(player(run, "loop").getBankruptOnDay() > 0);
			assertFalse("the other player must not be hit", run.getResult().getErrors().contains("fine"));
		} finally {
			ScriptSandbox.maxRuntimeMillis = old;
		}
	}

	@Test
	public void decimalNumbersForIntParametersAreCutLikeRhino() throws Exception {
		// real players pass computed numbers like 487.548 to tryLease(int) and offer(est, int); Rhino cut the decimals
		String js = example("Company_oli.js").replace("tryLease(100)", "tryLease(100.7)")
				.replace("applicationProfile.desiredSalary)", "applicationProfile.desiredSalary * 1.1)");
		assertTrue("test script not changed", js.contains("tryLease(100.7)") && js.contains("desiredSalary * 1.1)"));
		GameRun run = play(user("decimals", js));
		assertNoScriptError(run, "decimals");
	}

	@Test
	public void scriptErrorMakesPlayerBankrupt() throws Exception {
		GameRun run = play(user("broken", "company.doDaily = () => { null.boom(); };"));
		assertTrue(run.getResult().getErrors().contains("broken"));
		assertTrue(player(run, "broken").getDebug().toString().contains("TypeError"));
	}
}
