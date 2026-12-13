package de.oglimmer.cyc.api;

import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.HostAccess.TargetMappingPrecedence;
import org.graalvm.polyglot.Source;
import org.graalvm.polyglot.Value;

import de.oglimmer.cyc.collections.Container;
import de.oglimmer.cyc.collections.CycCollections;
import de.oglimmer.cyc.collections.DataPair;
import de.oglimmer.cyc.collections.ForEach;
import de.oglimmer.cyc.collections.JavaScriptList;
import de.oglimmer.cyc.collections.JavaScriptSet;
import de.oglimmer.cyc.collections.SortableContainer;
import de.oglimmer.cyc.collections.UnmodifiableCollection;
import de.oglimmer.cyc.collections.UnmodifiableIterator;
import de.oglimmer.cyc.collections.UnmodifiableList;
import de.oglimmer.cyc.collections.UnmodifiableSet;
import de.oglimmer.cyc.util.CountMap;
import de.oglimmer.cyc.util.SafeCountMap;
import de.oglimmer.cyc.util.SafeMap;

/**
 * Runs player JavaScript on GraalJS (latest ECMAScript). Scripts see only the public members of the game API
 * classes below: no Java class lookup, no files, no network, no threads, and every call is time-boxed.
 */
class ScriptSandbox implements AutoCloseable {

	/** Package-visible and not final, so tests can lower it. */
	static long maxRuntimeMillis = TimeUnit.SECONDS.toMillis(15);

	/** The classes whose public members player scripts may use (same list the old Rhino ClassShutter had). */
	private static final Class<?>[] VISIBLE = { ApplicationProfile.class, ApplicationProfiles.class, Company.class,
			DebugAdapter.class, Employee.class, Establishment.class, Food.class, FoodDelivery.class, FoodUnit.class,
			Grocer.class, HumanResources.class, InteriorAccessory.class, JobPosition.class, Menu.class,
			MenuEntry.class, GameView.class, RealEstateProfile.class, RealEstateProfiles.class, DailyStatistics.class, CountMap.class,
			SafeCountMap.class, SafeMap.class,
			// de.oglimmer.cyc.collections
			Container.class, CycCollections.class, DataPair.class, ForEach.class, JavaScriptList.class,
			JavaScriptSet.class, SortableContainer.class, UnmodifiableCollection.class, UnmodifiableIterator.class,
			UnmodifiableList.class, UnmodifiableSet.class,
			// JDK collections the API hands out
			Collection.class, List.class, Set.class, Iterator.class };

	static final HostAccess HOST_ACCESS = buildHostAccess();

	/**
	 * Runs before a v2 script: the globals Food, Job and Accessory. Reading a constant that does not exist (a typo
	 * like Food.CHIKEN) throws at once instead of giving undefined.
	 */
	static final Source V2_PRELUDE = Source.create("js", "(() => {\n"
			+ "  const constants = (name, keys) => new Proxy(Object.freeze(Object.fromEntries(keys.map(k => [k, k]))), {\n"
			+ "    get(t, k) {\n"
			+ "      if (typeof k === 'string' && /^[A-Z][A-Z_]*$/.test(k) && !(k in t)) throw new TypeError(`${name}.${k} does not exist`);\n"
			+ "      return t[k];\n"
			+ "    },\n"
			+ "  });\n"
			+ "  globalThis.Food = constants('Food', " + names(Food.values()) + ");\n"
			+ "  globalThis.Job = constants('Job', " + names(JobPosition.values()) + ");\n"
			+ "  globalThis.Accessory = constants('Accessory', " + names(InteriorAccessory.values()) + ");\n"
			+ "})();");

	private static String names(Enum<?>[] values) {
		return Stream.of(values).map(v -> "'" + v.name() + "'").collect(Collectors.joining(", ", "[", "]"));
	}

	// one engine for all games: GraalJS keeps the JIT-compiled player code in the engine, so a new engine per game
	// would throw it away and pay the compile cost again every game. Contexts (one per player) stay per game.
	private static final Engine ENGINE = Engine.newBuilder("js").option("engine.WarnInterpreterOnly", "false").build();
	private final List<Context> contexts = new ArrayList<>();
	private final ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "ScriptWatchdog");
		t.setDaemon(true);
		return t;
	});

	private static HostAccess buildHostAccess() {
		HostAccess.Builder b = HostAccess.newBuilder()
				// an allowed method also allows its overrides, e.g. List.get on UnmodifiableList and ArrayList
				.allowAccessInheritance(true)
				// JS functions may be assigned to the callback fields / passed to each()
				.allowImplementations(Runnable.class).allowImplementations(CallbackFunction.class)
				.allowImplementations(ForEach.class)
				// lets modern JS use API lists like arrays: list[0], list.length, for...of, list.map(...)
				.allowArrayAccess(true).allowListAccess(true).allowIterableAccess(true).allowIteratorAccess(true)
				// Rhino turned any value into a String for String parameters; keep old scripts working
				.targetTypeMapping(Value.class, String.class, v -> !v.isNull() && !v.isString(), Value::toString,
						TargetMappingPrecedence.LOWEST)
				// Rhino cut the decimals off when a script passed 487.5 to an int/long parameter; GraalJS refuses
				.targetTypeMapping(Value.class, Integer.class,
						v -> v.isNumber() && v.fitsInDouble() && fitsIn(v.asDouble(), Integer.MIN_VALUE, Integer.MAX_VALUE),
						v -> (int) v.asDouble(), TargetMappingPrecedence.LOWEST)
				.targetTypeMapping(Value.class, Long.class,
						v -> v.isNumber() && v.fitsInDouble() && fitsIn(v.asDouble(), Long.MIN_VALUE, Long.MAX_VALUE),
						v -> (long) v.asDouble(), TargetMappingPrecedence.LOWEST);
		for (Class<?> c : VISIBLE) {
			for (Method m : c.getMethods()) {
				if (isSafe(m)) {
					b.allowAccess(m);
				}
			}
			for (Field f : c.getFields()) {
				b.allowAccess(f);
			}
		}
		return b.build();
	}

	/** Blocks the reflection doors: getClass(), Enum.getDeclaringClass(), wait/notify. */
	/** Rhino also rejected NaN, Infinity and numbers outside the target range. */
	private static boolean fitsIn(double d, double min, double max) {
		return !Double.isNaN(d) && d >= min && d <= max;
	}

	private static boolean isSafe(Method m) {
		if (m.getReturnType() == Class.class) {
			return false;
		}
		if (m.getDeclaringClass() == Object.class) {
			return m.getName().equals("toString") || m.getName().equals("equals") || m.getName().equals("hashCode");
		}
		return !Modifier.isStatic(m.getModifiers()) || m.getDeclaringClass().getName().startsWith("de.oglimmer.");
	}

	/** A fresh, isolated JavaScript world for one player, with the globals company, out and console. */
	Context newContext(Company company, DebugAdapter out) {
		Context ctx = Context.newBuilder("js").engine(ENGINE).allowHostAccess(HOST_ACCESS)
				.allowHostClassLookup(className -> false).allowIO(false).allowCreateThread(false)
				.allowNativeAccess(false).allowCreateProcess(false).allowEnvironmentAccess(
						org.graalvm.polyglot.EnvironmentAccess.NONE)
				// getters as properties: company.cash calls getCash(), like Rhino did
				.allowExperimentalOptions(true).option("js.nashorn-compat", "true")
				// nashorn-compat drops to ES5 unless told otherwise
				.option("js.ecmascript-version", "latest")
				// a v2 script is a module: eval() gives back its exports, so the engine can read `export default`
				.option("js.esm-eval-returns-exports", "true")
				// Array.prototype methods (map, filter, ...) on API lists
				.option("js.foreign-object-prototype", "true")
				.out(OutputStream.nullOutputStream()).err(OutputStream.nullOutputStream()).build();
		contexts.add(ctx);
		Value bindings = ctx.getBindings("js");
		bindings.putMember("company", company);
		bindings.putMember("out", out);
		bindings.putMember("console", out);
		return ctx;
	}

	/**
	 * Runs one top-level call into a player's script. If it takes longer than {@link #maxRuntimeMillis} the
	 * player's context is cancelled, which makes the call throw a PolyglotException with isCancelled().
	 */
	void call(Context ctx, Runnable call) {
		ScheduledFuture<?> timeout = watchdog.schedule(() -> ctx.close(true), maxRuntimeMillis,
				TimeUnit.MILLISECONDS);
		try {
			call.run();
		} finally {
			timeout.cancel(false);
		}
	}

	@Override
	public void close() {
		watchdog.shutdownNow();
		for (Context ctx : contexts) {
			ctx.close(true);
		}
	}
}
