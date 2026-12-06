package dev.nooktech;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * The add-on's mixin config plugin, which changes nothing of what applies: it keeps a record of where each of the
 * add-on's hooks landed, so a GameTest can tell a Nookworks or game change that left one of them with no place
 * (nooktech.mixins.json lets an injector that finds none go by - {@code defaultRequire} 0 - so Nookworks alone, or a
 * player's game, never stops on it). After a mixin is applied to a class, each of its injector handlers is looked for in
 * that class: how many times the class's code calls it (0: the injector found no place) - counted when asked, not as
 * the mixin is applied, since MixinExtras' wrapping injectors go in after every mixin of a class is applied. Read as
 * {@link #loaded}, a {@link Supplier} of plain maps of the JDK's own types. Only where the hooks are counted - the test
 * server and the agent client ({@code mixin.debug.countInjections}): a player's game keeps no class here.
 */
public final class TecMixinPlugin implements IMixinConfigPlugin, Supplier<Map<String, Object>> {
    private static final String MERGED = "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;";
    /** The plugin Mixin made for the add-on's config, once it has: null where none was (in this class loader). */
    private static volatile @Nullable TecMixinPlugin loaded;

    /** What the plugin Mixin made has seen ({@link #get}); null where Mixin made none. */
    public static @Nullable Supplier<Map<String, Object>> loaded() {
        return loaded;
    }

    /** Each mixin's targets, as Mixin asked whether to apply it (class names, dotted). */
    private final Map<String, Set<String>> targets = new ConcurrentHashMap<>();
    /** Each injector handler applied, "mixin#handler@target", and where to count its calls: the class it went into. */
    private final List<Applied> applied = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Whether to keep any record (the hooks counted: a development run). */
    private final boolean counting = Boolean.getBoolean("mixin.debug.countInjections");

    private record Applied(String key, ClassNode target, String handler, String mixin) {}
    /** Mixins applied, as "mixin@target". */
    private final Set<String> done = ConcurrentHashMap.newKeySet();

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (this.counting) {
            this.targets.computeIfAbsent(mixinClassName, k -> ConcurrentHashMap.newKeySet()).add(targetClassName);
        }
        return true;
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (!this.counting) {
            return;
        }
        this.done.add(mixinClassName + "@" + targetClassName);
        ClassNode mixin = mixinInfo.getClassNode(0);
        for (MethodNode handler : mixin.methods) {
            if (injector(handler)) {
                this.applied.add(new Applied(mixinClassName + "#" + handler.name + "@" + targetClassName, targetClass, handler.name, mixinClassName));
            }
        }
    }

    /** How many times the code of the class {@code applied} went into calls its handler, as merged into it. */
    private static int count(Applied applied) {
        int calls = 0;
        for (MethodNode merged : applied.target().methods) {
            if (merged(merged, applied.handler(), applied.mixin())) {
                calls += calls(applied.target(), merged.name);
            }
        }
        return calls;
    }

    /** Whether {@code method} of a mixin is an injector's handler (Mixin's own, or MixinExtras'). */
    private static boolean injector(MethodNode method) {
        for (List<AnnotationNode> annotations : List.of(nullToEmpty(method.visibleAnnotations), nullToEmpty(method.invisibleAnnotations))) {
            for (AnnotationNode annotation : annotations) {
                String desc = annotation.desc;
                if (desc.startsWith("Lcom/llamalad7/mixinextras/injector/") || desc.equals("Lorg/spongepowered/asm/mixin/injection/Inject;")
                        || desc.equals("Lorg/spongepowered/asm/mixin/injection/Redirect;")
                        || desc.startsWith("Lorg/spongepowered/asm/mixin/injection/Modify")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static <T> List<T> nullToEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    /** Whether {@code method} of the target is the handler {@code name} merged in from {@code mixinClassName} (renamed or not). */
    private static boolean merged(MethodNode method, String name, String mixinClassName) {
        if (!method.name.equals(name) && !method.name.endsWith("$" + name)) {
            return false;
        }
        for (List<AnnotationNode> annotations : List.of(nullToEmpty(method.visibleAnnotations), nullToEmpty(method.invisibleAnnotations))) {
            for (AnnotationNode annotation : annotations) {
                if (annotation.desc.equals(MERGED) && annotation.values != null) {
                    for (int i = 0; i + 1 < annotation.values.size(); i += 2) {
                        if ("mixin".equals(annotation.values.get(i))) {
                            return mixinClassName.equals(annotation.values.get(i + 1));
                        }
                    }
                }
            }
        }
        return true; // not marked: its name alone
    }

    /** How many times the code of {@code target} calls its method {@code name}. */
    private static int calls(ClassNode target, String name) {
        int calls = 0;
        for (MethodNode method : target.methods) {
            if (method.instructions == null) {
                continue;
            }
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(target.name) && call.name.equals(name)) {
                    calls++;
                } else if (insn instanceof InvokeDynamicInsnNode indy) {
                    for (Object arg : indy.bsmArgs) {
                        if (arg instanceof Handle handle && handle.getOwner().equals(target.name) && handle.getName().equals(name)) {
                            calls++;
                        }
                    }
                }
            }
        }
        return calls;
    }

    /**
     * What it has seen: "targets" (mixin to its target classes), "applied" ("mixin#handler@target" to the calls found) and
     * "done" ("mixin@target" for each mixin applied) - copies, of the JDK's own types.
     */
    @Override
    public Map<String, Object> get() {
        Map<String, Object> seen = new HashMap<>();
        Map<String, Set<String>> targets = new HashMap<>();
        this.targets.forEach((mixin, classes) -> targets.put(mixin, Set.copyOf(classes)));
        seen.put("targets", targets);
        Map<String, Integer> calls = new HashMap<>();
        for (Applied applied : this.applied) {
            calls.merge(applied.key(), count(applied), Integer::sum);
        }
        seen.put("applied", calls);
        seen.put("done", Set.copyOf(this.done));
        return seen;
    }

    @Override
    public void onLoad(String mixinPackage) {
        loaded = this;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
