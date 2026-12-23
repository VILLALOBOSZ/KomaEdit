package com.komainu.moxia.studio.tools;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Una herramienta de la etapa Herramientas del Studio: sus ajustes, la orden que manda Construir, los permisos que
 * pide y lo que hay que comprobar antes. No sabe nada de Minecraft ni de la pantalla, así que todo se prueba fuera
 * del juego.
 *
 * <p>Construir manda exactamente la orden de {@link #command}, la misma que escribiría el jugador: el servidor la
 * analiza, comprueba los permisos y la ejecuta como siempre. La tarjeta no repite ninguna lógica del servidor.</p>
 *
 * <p>Textos: {@code gui.komaedit.tools.<id>} (nombre), {@code ….description} y {@code ….build} (botón).</p>
 */
public abstract class ToolCard {
    private final String id;
    private final ToolTarget target;
    private final List<String> keywords;
    private final List<ToolParam> params;
    private final ToolValues defaults;

    protected ToolCard(String id, ToolTarget target, List<String> keywords, List<ToolParam> params) {
        this.id = id;
        this.target = target;
        this.keywords = List.copyOf(keywords);
        this.params = List.copyOf(params);
        this.defaults = ToolValues.defaults(this.params);
    }

    public final String id() {
        return id;
    }

    /**
     * Sobre qué trabaja con estos valores: con el interruptor en {@link ToolUse#BRUSH}, el pincel de la mano; si no,
     * lo de la tarjeta (la selección, donde haces clic…) o lo de su modo ({@link #modeTarget}).
     */
    public final ToolTarget target(ToolValues values) {
        return use(values) == ToolUse.BRUSH ? ToolTarget.HAND : modeTarget(values);
    }

    /**
     * Sobre qué trabaja sin el pincel. De serie, lo de la tarjeta; una tarjeta cuyos modos trabajan sobre cosas
     * distintas (Medir y anotar: la regla se queda, la nota va donde haces clic y la vista es donde estás; el agua: la
     * cascada con los puntos y el relleno donde haces clic) lo cambia.
     */
    protected ToolTarget modeTarget(ToolValues values) {
        return target;
    }

    /** Cómo se usa con estos valores (el interruptor de arriba), o {@code null} si solo hay una manera. */
    public final ToolUse use(ToolValues values) {
        return values.has(ToolUse.PARAM) ? ToolUse.byId(values.choice(ToolUse.PARAM)) : null;
    }

    /** Las maneras de usarla que ofrece su interruptor; vacío si solo hay una. */
    public final List<ToolUse> uses() {
        for (ToolParam param : params) {
            if (param instanceof ToolParam.Choice choice && choice.id().equals(ToolUse.PARAM)) {
                return choice.options().stream().map(ToolUse::byId).toList();
            }
        }
        return List.of();
    }

    /** Palabras que también la encuentran en el buscador: la orden, sus alias y sinónimos. */
    public final List<String> keywords() {
        return keywords;
    }

    public final List<ToolParam> params() {
        return params;
    }

    public final ToolValues defaults() {
        return defaults;
    }

    public final String nameKey() {
        return "gui.komaedit.tools." + id;
    }

    public final String descriptionKey() {
        return nameKey() + ".description";
    }

    /** Texto del botón Construir de esta herramienta («Plantar», «Tallar», «Contar»…). */
    public final String buildKey() {
        return nameKey() + ".build";
    }

    /** El botón Construir con estos valores: con el pincel, «Al pincel» (lo deja en la mano); si no, el suyo. */
    public String buildKey(ToolValues values) {
        return use(values) == ToolUse.BRUSH ? BRUSH_BUILD_KEY : buildKey();
    }

    /** Texto del botón Construir de cualquier tarjeta con el interruptor en el pincel. */
    public static final String BRUSH_BUILD_KEY = "gui.komaedit.tools.build.brush";

    /**
     * La etiqueta de un ajuste en esta tarjeta: de serie la compartida ({@code gui.komaedit.tools.param.<id>}); una
     * tarjeta la cambia si en ella el ajuste es otra cosa (la huella de Pintar se guarda como {@code stamp}).
     */
    public String labelKey(ToolParam param) {
        return param.labelKey();
    }

    /**
     * El ajuste que dice qué hace la herramienta (el modo de Retocar, cómo pinta Pintar): sale el primero, antes de
     * las galerías y los presets, que dependen de él. {@code null} si no hay.
     */
    public String modeParam() {
        return null;
    }

    /** Ayuda de un ajuste en esta tarjeta: {@code gui.komaedit.tools.<id>.help.<ajuste>}. */
    public final String helpKey(ToolParam param) {
        return nameKey() + ".help." + param.id();
    }

    /**
     * Los extremos de un número en palabras, {@code bajo|alto}: {@code gui.komaedit.tools.<id>.ends.<ajuste>}. Es
     * opcional: sin traducción, la fila no los enseña.
     */
    public final String endsKey(ToolParam param) {
        return nameKey() + ".ends." + param.id();
    }

    /** La orden de Construir, sin barra. {@code preview} añade la bandera de vista previa si la admite. */
    public abstract String command(ToolValues values, boolean preview);

    /** Nodos de permiso que necesita Construir con estos valores (todos). */
    public abstract List<String> permissions(ToolValues values);

    /**
     * Si con estos valores la herramienta es solo del cliente (la regla, guardar vistas): su orden es
     * {@code kegui …}, que atiende el propio cliente aunque la mande el Studio, y no pasa por el servidor.
     */
    public boolean clientOnly(ToolValues values) {
        return false;
    }

    /** Si Construir admite la vista previa universal ({@code -v}). */
    public boolean previewable() {
        return true;
    }

    /** Si Construir admite la vista previa universal con estos valores: un pincel nunca (tiene la suya). */
    public boolean previewable(ToolValues values) {
        return use(values) != ToolUse.BRUSH && previewable();
    }

    /** Bandera de vista previa: {@code -v} salvo donde la orden ya usa {@code -v} para otra cosa. */
    public String previewFlag() {
        return "-v";
    }

    /** Más botones de la tarjeta (todos los que puede llegar a enseñar). */
    public List<ToolAction> actions() {
        return List.of();
    }

    /** Los botones que se ven con estos valores (estimar solo donde la orden sabe); de serie, todos. */
    public List<ToolAction> actions(ToolValues values) {
        return actions();
    }

    /**
     * La orden que manda la tarjeta al elegirla en el Studio, o {@code null}: el editor de displays se abre solo, así
     * un clic en un display lo elige sin buscar el botón.
     */
    public String selectCommand() {
        return null;
    }

    /** Ajustes rápidos («Joven», «Viejo»…): cada uno cambia unos pocos valores sobre los de serie. */
    public List<ToolPreset> presets() {
        return List.of();
    }

    /** Los presets que se ven con estos valores (los del modo elegido); de serie, todos. */
    public List<ToolPreset> presets(ToolValues values) {
        return presets();
    }

    /**
     * Los ajustes que se ven siempre en la tarjeta; los demás quedan plegados en «Más ajustes». Vacío: todos menos
     * máscara, semilla y variación, que casi nunca se tocan.
     */
    public List<String> essentials() {
        return List.of();
    }

    /** Si el ajuste se ve sin abrir «Más ajustes». */
    public final boolean essential(ToolParam param) {
        List<String> chosen = essentials();
        return chosen.isEmpty() ? !ADVANCED.contains(param.id()) : chosen.contains(param.id());
    }

    /**
     * Los esenciales que en una pantalla pequeña pasan a «Más ajustes» para que lo demás quepa sin desplazarse: solo
     * los que ya valen de serie.
     */
    public Set<String> foldedWhenCompact() {
        return Set.of();
    }

    private static final Set<String> ADVANCED = Set.of("mask", "seed", "variation");

    /**
     * Filas que enseña como mucho la galería de {@code paramId} (las demás, con ‹ ›). Una tarjeta con dos galerías
     * las acorta para que sus ajustes quepan a la vista; de serie, las que deje la pantalla.
     */
    public int galleryRows(String paramId) {
        return Integer.MAX_VALUE;
    }

    /** Lo que vale un ajuste en automático, para enseñarlo en gris ({@code null} si no se sabe). */
    public String autoHint(String paramId, ToolValues values) {
        return null;
    }

    /** Problemas de los valores (texto vacío, opciones que no casan…). */
    public List<ToolProblem> validate(ToolValues values) {
        return List.of();
    }

    /** Todos los nodos que la tarjeta puede llegar a pedir, para preguntárselos al servidor. */
    public Set<String> allPermissions() {
        Set<String> nodes = new LinkedHashSet<>(permissions(defaults));
        for (ToolAction action : actions()) {
            nodes.addAll(action.permissions());
        }
        return nodes;
    }

    /** El primer nodo que falta para Construir, o {@code null}. */
    public final String missingPermission(ToolValues values, ToolContext context) {
        for (String node : permissions(values)) {
            if (!context.allows(node)) {
                return node;
            }
        }
        return null;
    }

    /** Nodos de una acción: los suyos o, si no declara ninguno, los de Construir con estos valores. */
    public final List<String> actionPermissions(ToolAction action, ToolValues values) {
        return action.permissions().isEmpty() ? permissions(values) : action.permissions();
    }

    /** El primer nodo que falta para una acción, o {@code null}. */
    public final String missingPermission(ToolAction action, ToolValues values, ToolContext context) {
        for (String node : actionPermissions(action, values)) {
            if (!context.allows(node)) {
                return node;
            }
        }
        return null;
    }

    /** Si al jugador le falta todo: ni Construir ni ninguna acción. La tarjeta sale apagada en la lista. */
    public boolean locked(ToolContext context) {
        if (!context.known()) {
            return false;
        }
        for (String node : allPermissions()) {
            if (context.allows(node)) {
                return false;
            }
        }
        return true;
    }

    /** Lo que falta en el mundo para Construir (selección, puntos), según {@link #target(ToolValues)}. */
    public ToolProblem requirement(ToolValues values, ToolContext context) {
        return switch (target(values)) {
            case SELECTION -> context.known() && !context.hasSelection()
                    ? ToolProblem.error("no_selection") : null;
            case PATH_OR_SELECTION -> context.known() && context.pathPoints() < 2 && !context.hasSelection()
                    ? ToolProblem.error("no_path_or_selection") : null;
            default -> null;
        };
    }

    /**
     * Todo lo que impide o avisa al construir: permisos, lo que falta en el mundo y la validación, en ese orden.
     * El primero bloqueante apaga el botón.
     */
    public final List<ToolProblem> problems(ToolValues values, ToolContext context) {
        List<ToolProblem> problems = new ArrayList<>();
        String missing = missingPermission(values, context);
        if (missing != null) {
            problems.add(ToolProblem.error("permission", missing));
        }
        ToolProblem requirement = requirement(values, context);
        if (requirement != null) {
            problems.add(requirement);
        }
        for (ToolParam param : params) {
            if (!param.visible(values)) {
                // Lo que no se ve no va en la orden: no puede bloquearla sin que se sepa por qué.
                continue;
            }
            String text = switch (param) {
                case ToolParam.Text ignored -> values.text(param.id());
                case ToolParam.Block ignored -> values.block(param.id());
                default -> null;
            };
            if (text != null && !legal(text)) {
                problems.add(ToolProblem.error("illegal_character", param.id()));
            }
        }
        problems.addAll(validate(values));
        return problems;
    }

    /**
     * Minecraft echa del servidor a quien manda una orden con {@code §} o caracteres de control: la tarjeta no deja
     * construir con ellos.
     */
    public static boolean legal(String text) {
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == '§' || character < ' ' || character == 127) {
                return false;
            }
        }
        return true;
    }

    public final boolean blocked(ToolValues values, ToolContext context) {
        return problems(values, context).stream().anyMatch(ToolProblem::blocking);
    }

    /**
     * Valores con un ajuste rápido: un estado completo y conocido. Se parte de los de serie, se conserva lo que el
     * jugador eligió y no es forma ({@link #keptByPresets}) y encima van los del preset. Así nada se queda con lo de
     * un preset anterior («Pelado» y luego «Joven» vuelve a tener copa).
     */
    public ToolValues apply(ToolValues values, ToolPreset preset) {
        ToolValues result = defaults;
        for (ToolParam param : params) {
            if (keptByPresets(param) && !preset.values().containsKey(param.id())) {
                result = result.with(param.id(), stored(values, param));
            }
        }
        for (Map.Entry<String, Object> entry : preset.values().entrySet()) {
            result = result.with(entry.getKey(), entry.getValue());
        }
        return result;
    }

    /**
     * Lo que un preset no devuelve al de serie: qué es (la especie, el tipo, el sello), los materiales, los textos
     * (el del rótulo, la máscara, la paleta), la semilla y los interruptores que ningún preset de la tarjeta toca
     * (cómo se coloca: vista previa en cada clic, reemplazar, raíces). Todo lo demás es la forma, y la pone el preset.
     */
    protected boolean keptByPresets(ToolParam param) {
        return switch (param) {
            case ToolParam.Choice choice -> choice.style() == ToolParam.Choice.Style.GALLERY
                    || choice.style() == ToolParam.Choice.Style.SEARCH
                    || choice.style() == ToolParam.Choice.Style.SWITCH;
            case ToolParam.Block ignored -> true;
            case ToolParam.Text ignored -> true;
            case ToolParam.Number number -> number.id().equals("seed");
            case ToolParam.Toggle toggle -> presets().stream()
                    .noneMatch(preset -> preset.values().containsKey(toggle.id()));
        };
    }

    private static Object stored(ToolValues values, ToolParam param) {
        return switch (param) {
            case ToolParam.Number ignored -> values.number(param.id());
            case ToolParam.Choice ignored -> values.choice(param.id());
            case ToolParam.Toggle ignored -> values.toggle(param.id());
            case ToolParam.Block ignored -> values.block(param.id());
            case ToolParam.Text ignored -> values.text(param.id());
        };
    }

    /** Si los valores son ya los que deja el preset (su pastilla sale marcada). */
    public final boolean matches(ToolValues values, ToolPreset preset) {
        return apply(values, preset).equals(values);
    }

    /** Lee un preset guardado en el servidor ({@code #nombre}) en valores de la tarjeta; solo árboles y rocas. */
    public ToolValues parsePreset(String settings) {
        throw new UnsupportedOperationException(id + " no tiene presets guardados");
    }

    /** Si la tarjeta lee los presets guardados del jugador. */
    public boolean savedPresets() {
        return false;
    }

    /** La orden de una acción que pide nombre, con el nombre ya puesto. */
    public static String withName(String command, String name) {
        return command.replace(NAME_PLACEHOLDER, name);
    }

    /** Hueco del nombre en la orden de una acción con {@link ToolAction#needsName()}. */
    public static final String NAME_PLACEHOLDER = "\u0000name\u0000";

    // ── Ayudas para las subclases ───────────────────────────────────────────────────────────────────────

    protected static ToolParam.Number number(String id, int min, int max, int step, int bigStep, int defaultValue) {
        return new ToolParam.Number(id, new com.komainu.moxia.studio.NumericRange(min, max, step, bigStep),
                defaultValue, 0, false, null, null);
    }

    /**
     * Número que de serie no lleva bandera. {@code start} es desde donde arranca al tocarlo si la tarjeta no sabe
     * cuánto vale en automático ({@link #autoHint}).
     */
    protected static ToolParam.Number auto(String id, int min, int max, int step, int bigStep, int decimals,
                                           int start) {
        return new ToolParam.Number(id, new com.komainu.moxia.studio.NumericRange(min, max, step, bigStep), start,
                decimals, true, null, null);
    }

    protected static ToolParam.Number decimal(String id, int min, int max, int step, int bigStep, int defaultValue,
                                              int decimals) {
        return new ToolParam.Number(id, new com.komainu.moxia.studio.NumericRange(min, max, step, bigStep),
                defaultValue, decimals, false, null, null);
    }

    /** El mismo ajuste, visible solo cuando {@code condition} lo dice (y lo que ya pidiera antes). */
    protected static ToolParam when(java.util.function.Predicate<ToolValues> condition, ToolParam param) {
        java.util.function.Predicate<ToolValues> shown = param.shown().and(condition);
        return switch (param) {
            case ToolParam.Number number -> new ToolParam.Number(number.id(), number.range(), number.defaultValue(),
                    number.decimals(), number.auto(), number.unit(), shown);
            case ToolParam.Choice choice -> new ToolParam.Choice(choice.id(), choice.options(), choice.defaultValue(),
                    choice.style(), choice.source(), shown);
            case ToolParam.Toggle toggle -> new ToolParam.Toggle(toggle.id(), toggle.defaultValue(), shown);
            case ToolParam.Block block -> new ToolParam.Block(block.id(), block.defaultValue(), shown);
            case ToolParam.Text text -> new ToolParam.Text(text.id(), text.defaultValue(), text.maxLength(),
                    text.required(), shown);
        };
    }

    protected static ToolParam.Choice choice(String id, ToolParam.Choice.Style style, String... options) {
        return new ToolParam.Choice(id, List.of(options), options[0], style, "", null);
    }

    protected static ToolParam.Block block(String id, String defaultValue) {
        return new ToolParam.Block(id, defaultValue, null);
    }

    /** Semilla: en automático, una al azar en cada orden (el chat la dice para repetirla). */
    protected static ToolParam.Number seed() {
        return auto("seed", 0, 999_999_999, 1, 1_000, 0, 0);
    }

    /**
     * El interruptor de arriba de la tarjeta: las dos maneras de usarla, la primera de serie. Con él,
     * {@link #target(ToolValues)}, {@link #buildKey(ToolValues)} y {@link #previewable(ToolValues)} siguen a lo
     * elegido, y la tarjeta arma una orden u otra en {@link #command}.
     */
    protected static ToolParam.Choice use(ToolUse first, ToolUse second) {
        return new ToolParam.Choice(ToolUse.PARAM, List.of(first.id(), second.id()), first.id(),
                ToolParam.Choice.Style.SWITCH, "", null);
    }

    /** El mismo ajuste, visible solo con el interruptor en {@code use}. */
    protected static ToolParam only(ToolUse use, ToolParam param) {
        return when(values -> !values.has(ToolUse.PARAM) || values.choice(ToolUse.PARAM).equals(use.id()), param);
    }

    protected static ToolParam.Toggle toggle(String id, boolean defaultValue) {
        return new ToolParam.Toggle(id, defaultValue, null);
    }

    protected static ToolParam.Text mask() {
        return new ToolParam.Text("mask", "", 128, false, null);
    }

    /** Los ajustes de texto que van a una bandera no pueden llevar espacios (partirían la orden). */
    protected static void noSpaces(ToolValues values, String id, List<ToolProblem> problems) {
        if (!values.param(id).visible(values)) {
            return;
        }
        String value = values.param(id) instanceof ToolParam.Block ? values.block(id) : values.text(id);
        if (value != null && value.strip().contains(" ")) {
            problems.add(ToolProblem.error("spaces", id));
        }
    }
}
