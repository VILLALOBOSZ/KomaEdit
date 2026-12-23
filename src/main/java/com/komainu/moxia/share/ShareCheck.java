package com.komainu.moxia.share;

import com.komainu.moxia.gradient.BlockSpec;
import com.komainu.moxia.progress.ProgressLine;
import com.komainu.moxia.shape.tube.TubeFormula;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lo que necesita un {@link ShareKind} para comprobar un elemento recibido: los bloques del servidor, los límites y
 * dónde apuntar los avisos. Los bloques que faltan se cambian por el más parecido ({@link BlockSubstitutes}) y cada
 * cambio se apunta una vez por elemento.
 */
public final class ShareCheck {
    /** Cambios de bloque y avisos distintos que se enseñan de cada elemento; de los demás, cuántos son. */
    private static final int MAX_SHOWN = 40;
    private final BlockCatalog blocks;
    private final ShareLimits limits;
    private final Map<String, String> substitutes = new LinkedHashMap<>();
    /** El catálogo listo para buscar parecidos, al primer bloque que falta. */
    private BlockSubstitutes index;
    private final Set<String> warnings = new LinkedHashSet<>();
    private final Map<String, String> replaced = new LinkedHashMap<>();

    public ShareCheck(BlockCatalog blocks, ShareLimits limits) {
        this.blocks = blocks;
        this.limits = limits;
    }

    public BlockCatalog blocks() {
        return blocks;
    }

    public ShareLimits limits() {
        return limits;
    }

    /** Empieza un elemento: los avisos y los cambios de bloque se cuentan por elemento. */
    public void begin() {
        warnings.clear();
        replaced.clear();
    }

    /** Los avisos del elemento, con los bloques cambiados juntos en uno. */
    public List<String> warnings() {
        List<String> result = new ArrayList<>();
        if (!replaced.isEmpty()) {
            String pairs = replaced.entrySet().stream().limit(MAX_SHOWN)
                    .map(entry -> entry.getKey() + " → " + brief(entry.getValue())).collect(Collectors.joining(", "));
            result.add("Bloques que no hay en este servidor: " + pairs + (replaced.size() > MAX_SHOWN
                    ? " y " + ProgressLine.group(replaced.size() - MAX_SHOWN) + " más" : ""));
        }
        warnings.stream().limit(MAX_SHOWN).forEach(result::add);
        if (warnings.size() > MAX_SHOWN) {
            result.add("Y " + ProgressLine.group(warnings.size() - MAX_SHOWN) + " avisos más");
        }
        return List.copyOf(result);
    }

    /** Los cambios de bloque del elemento (el que falta → el que se pone). */
    public Map<String, String> replaced() {
        return Map.copyOf(replaced);
    }

    public void warn(String message) {
        warnings.add(message);
    }

    /**
     * Un bloque con sus propiedades ({@code oak_stairs[facing=east]}) listo para este servidor: el mismo, el más
     * parecido si no existe (con las propiedades que también tenga) o aire.
     *
     * @return el bloque en forma {@code espacio:id[propiedades]}
     */
    public String block(String spec) {
        BlockSpec parsed = BlockSpec.parse(spec);
        String id = parsed.id();
        String target = id;
        if (BlockSubstitutes.restricted(id)) {
            target = BlockSubstitutes.AIR;
            warn("Bloques de administración cambiados por aire: " + brief(id));
        } else if (!blocks.has(id)) {
            if (index == null) {
                index = new BlockSubstitutes(blocks);
            }
            target = substitutes.computeIfAbsent(id, index::best);
            replaced.put(brief(id), target);
        }
        List<String> dropped = new ArrayList<>();
        Map<String, String> properties = BlockSubstitutes.keepValid(target, parsed.properties(), blocks,
                target.equals(id) ? dropped : null);
        if (!dropped.isEmpty()) {
            warn("Propiedades que " + brief(id) + " no tiene aquí: " + String.join(", ", dropped));
        }
        return new BlockSpec(target, properties).toString();
    }

    /** Un patrón o una máscara de WorldEdit con sus bloques ya comprobados. */
    public String pattern(String what, String text) {
        String value = ShareText.setting(what, text, 1024);
        return PatternBlocks.rewrite(value, this::block);
    }

    /** Una fórmula: pasa por el compilador de {@link TubeFormula} (sin variables ni funciones peligrosas) o lanza. */
    public String formula(String source) {
        TubeFormula.compile(source);
        return source.strip();
    }

    private static String brief(String id) {
        return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
    }
}
