package com.komainu.moxia.roof;

/**
 * Cuántos bloques sube y baja como mucho un tejado desde lo alto de los muros: el alto que se lee del mundo antes de
 * calcularlo. Se queda un poco largo a propósito; si aun así algo cae fuera de lo leído (plantas raras, {@code -d}), el
 * tejado solo se pone ahí donde haya aire ({@link SnapshotRoofWorld}).
 */
public record RoofReach(int rise, int drop) {
    /** Redondeo de las piezas a medio bloque y lo que una columna baja hasta su vecina. */
    private static final int SLACK = 2;

    /** @param sizeX lo que mide la planta (con {@code -d}, la selección donde se busca) */
    public static RoofReach of(RoofSettings settings, int sizeX, int sizeZ) {
        double overhang = settings.overhang();
        double half = Math.min(sizeX, sizeZ) / 2.0;
        double slope = settings.slope();
        double height = settings.height();
        boolean given = !Double.isNaN(height);
        // Lo alto de la cumbre, lo que cuelga el alero y la pendiente que marca el grosor en vertical.
        double top;
        double eave = slope * overhang;
        double steep = slope;
        switch (settings.type()) {
            case HIP -> top = slope * half;
            // El caballete puede ir a lo largo de cualquiera de los dos ejes.
            case GABLE, GABLET -> top = slope * Math.max(sizeX, sizeZ) / 2.0;
            case MANSARD -> {
                steep = Math.max(2.0, slope + 1.0);
                top = steep * Math.min(half, settings.breakDepth() > 0 ? settings.breakDepth() : 2.0) + slope * half;
                eave = overhang;
            }
            case SHED -> {
                boolean alongX = settings.lowSide() != null && settings.lowSide().dx() != 0;
                top = slope * ((alongX ? sizeX : sizeZ) + overhang);
            }
            case PAGODA -> {
                double reach = Math.max(0.25, half - 0.5);
                double peak = given ? height : 0.85 * slope * half;
                steep = 1.5 * peak / reach;
                top = peak + 0.5 + 0.5 * overhang;
                eave = 0.4 * overhang;
            }
            case DOME -> {
                top = given ? height : slope * (half + overhang);
                eave = 0.0;
                steep = 0.0;
            }
            case CONE, SPIRE -> {
                double peak = half + 0.5;
                if (given) {
                    // Con -h la pendiente sale de la altura: en una torre pequeña es mucho mayor que la de -p.
                    double nearest = Math.hypot(sizeX % 2 == 0 ? 0.5 : 0.0, sizeZ % 2 == 0 ? 0.5 : 0.0);
                    double ring = Math.floor(half + overhang - nearest) + 0.5 - overhang;
                    peak = Math.max(0.5, Math.min(ring, half - 0.25));
                    steep = Math.max(0.1, height / peak);
                }
                top = Math.max(given ? height : 0.0, steep * peak);
                eave = steep * (overhang + 0.6);
            }
            default -> {
                top = settings.thickness() + settings.parapet();
                eave = 0.0;
                steep = 0.0;
            }
        }
        if (settings.dormers() > 0) {
            top = Math.max(top, RoofGenerator.DORMER_WALL + RoofGenerator.DORMER_HALF_WIDTH + 1.0);
        }
        double layer = settings.thickness() * Math.sqrt(1.0 + steep * steep);
        return new RoofReach(Math.min((int) Math.ceil(top) + SLACK, RoofGenerator.MAX_HEIGHT),
                (int) Math.ceil(eave + layer) + SLACK);
    }

    /**
     * Los niveles que se leen, {@code {desde, hasta}}: todos o, si con {@code columns} columnas pasan de {@code most}
     * bloques, los de abajo, que es donde el tejado puede tocar algo.
     *
     * @param base   primera capa por encima de los muros
     * @param lowest hasta dónde hay que leer por debajo en cualquier caso (con {@code -d}, los muros)
     */
    public int[] levels(int base, int lowest, long columns, long most) {
        int low = Math.min(lowest, base - drop);
        return new int[]{low, (int) Math.max(base, Math.min(base + rise, low + most / columns - 1))};
    }
}
