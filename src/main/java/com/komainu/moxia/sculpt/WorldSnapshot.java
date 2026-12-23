package com.komainu.moxia.sculpt;

import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.world.World;
import com.sk89q.worldedit.world.block.BlockState;
import com.sk89q.worldedit.world.block.BlockTypes;

import java.util.Objects;
import java.util.function.LongSupplier;

public final class WorldSnapshot {
    /** El aire de fuera de la foto, al primer uso: capturar no necesita los registros de WorldEdit (las pruebas). */
    private static final class Air {
        private static final BlockState STATE = Objects.requireNonNull(BlockTypes.AIR).getDefaultState();
    }

    private final int minimumX;
    private final int minimumY;
    private final int minimumZ;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final BlockState[] blocks;

    private WorldSnapshot(
            int minimumX,
            int minimumY,
            int minimumZ,
            int sizeX,
            int sizeY,
            int sizeZ,
            BlockState[] blocks
    ) {
        this.minimumX = minimumX;
        this.minimumY = minimumY;
        this.minimumZ = minimumZ;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.blocks = blocks;
    }

    public static WorldSnapshot capture(World world, BlockVector3 center, int horizontalRadius, int verticalRadius) {
        Capture capture = begin(world, center, horizontalRadius, verticalRadius);
        while (!capture.complete()) {
            capture.step(Integer.MAX_VALUE, Long.MAX_VALUE);
        }
        return capture.finish();
    }

    public static Capture begin(World world, BlockVector3 center, int horizontalRadius, int verticalRadius) {
        int minimumX = center.x() - horizontalRadius;
        int maximumX = center.x() + horizontalRadius;
        int minimumY = Math.max(world.getMinY(), center.y() - verticalRadius);
        int maximumY = Math.min(world.getMaxY(), center.y() + verticalRadius);
        int minimumZ = center.z() - horizontalRadius;
        int maximumZ = center.z() + horizontalRadius;
        int sizeX = maximumX - minimumX + 1;
        int sizeY = maximumY - minimumY + 1;
        int sizeZ = maximumZ - minimumZ + 1;
        BlockState[] blocks = new BlockState[Math.multiplyExact(Math.multiplyExact(sizeX, sizeY), sizeZ)];
        return new Capture(world, minimumX, minimumY, minimumZ, sizeX, sizeY, sizeZ, blocks);
    }

    public BlockState get(int x, int y, int z) {
        if (!contains(x, y, z)) {
            return Air.STATE;
        }
        int localX = x - minimumX;
        int localY = y - minimumY;
        int localZ = z - minimumZ;
        return blocks[(localY * sizeZ + localZ) * sizeX + localX];
    }

    public boolean contains(int x, int y, int z) {
        return x >= minimumX && x < minimumX + sizeX
                && y >= minimumY && y < minimumY + sizeY
                && z >= minimumZ && z < minimumZ + sizeZ;
    }

    /** Estados distintos de la captura, para clasificarlos una sola vez cada uno. */
    public java.util.Set<BlockState> distinctStates() {
        java.util.Set<BlockState> states = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (BlockState state : blocks) {
            states.add(state);
        }
        return states;
    }

    public int minimumY() {
        return minimumY;
    }

    public int maximumY() {
        return minimumY + sizeY - 1;
    }

    /** Esquina menor de la caja capturada. */
    public BlockVector3 minimum() {
        return BlockVector3.at(minimumX, minimumY, minimumZ);
    }

    /** Esquina mayor de la caja capturada. */
    public BlockVector3 maximum() {
        return BlockVector3.at(minimumX + sizeX - 1, minimumY + sizeY - 1, minimumZ + sizeZ - 1);
    }

    /**
     * La lectura de la foto por tramos: chunk a chunk y, dentro de cada uno, por capas, como la de la selección
     * ({@code RegionReader}). Por capas de la caja entera, los chunks sin cargar se cargaban una vez por capa.
     */
    public static final class Capture {
        /**
         * Cada cuántos bloques se mira el reloj (y al pasar a otro chunk, que puede haber que cargarlo): mirarlo cuesta
         * casi lo que leer un bloque de un chunk cargado.
         */
        public static final int CHECK_EVERY = 64;
        private final World world;
        private final int minimumX;
        private final int minimumY;
        private final int minimumZ;
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final BlockState[] blocks;
        private int captured;
        /** El chunk que se lee (sus bordes, dentro de la caja) y la posición siguiente, desde la esquina de la caja. */
        private int chunkX;
        private int chunkZ;
        private int fromX;
        private int toX;
        private int fromZ;
        private int toZ;
        private int localX;
        private int localY;
        private int localZ;

        private Capture(
                World world,
                int minimumX,
                int minimumY,
                int minimumZ,
                int sizeX,
                int sizeY,
                int sizeZ,
                BlockState[] blocks
        ) {
            this.world = world;
            this.minimumX = minimumX;
            this.minimumY = minimumY;
            this.minimumZ = minimumZ;
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
            this.blocks = blocks;
            enter(minimumX >> 4, minimumZ >> 4);
        }

        private void enter(int nextChunkX, int nextChunkZ) {
            chunkX = nextChunkX;
            chunkZ = nextChunkZ;
            fromX = Math.max(0, (chunkX << 4) - minimumX);
            toX = Math.min(sizeX - 1, (chunkX << 4) + 15 - minimumX);
            fromZ = Math.max(0, (chunkZ << 4) - minimumZ);
            toZ = Math.min(sizeZ - 1, (chunkZ << 4) + 15 - minimumZ);
            localX = fromX;
            localY = 0;
            localZ = fromZ;
        }

        /** La posición siguiente; {@code true} si es la primera de otro chunk. */
        private boolean advance() {
            if (++localX <= toX) {
                return false;
            }
            localX = fromX;
            if (++localZ <= toZ) {
                return false;
            }
            localZ = fromZ;
            if (++localY < sizeY) {
                return false;
            }
            if (toX < sizeX - 1) {
                enter(chunkX + 1, chunkZ);
            } else {
                enter(minimumX >> 4, chunkZ + 1);
            }
            return true;
        }

        public int step(int maximumBlocks, long deadlineNanos) {
            return step(maximumBlocks, deadlineNanos, System::nanoTime);
        }

        /** Como {@link #step(int, long)}, con el reloj en nanosegundos que mide el plazo (las pruebas usan uno falso). */
        public int step(int maximumBlocks, long deadlineNanos, LongSupplier clock) {
            int processed = 0;
            boolean newChunk = true;
            while (captured < blocks.length && processed < maximumBlocks
                    && (!newChunk && (processed & (CHECK_EVERY - 1)) != 0 || clock.getAsLong() < deadlineNanos)) {
                blocks[(localY * sizeZ + localZ) * sizeX + localX] = world.getBlock(BlockVector3.at(
                        minimumX + localX,
                        minimumY + localY,
                        minimumZ + localZ
                ));
                captured++;
                processed++;
                newChunk = advance();
            }
            return processed;
        }

        public boolean complete() {
            return captured >= blocks.length;
        }

        public int captured() {
            return captured;
        }

        public int total() {
            return blocks.length;
        }

        public WorldSnapshot finish() {
            if (!complete()) {
                throw new IllegalStateException("La captura todavía no está completa");
            }
            return new WorldSnapshot(minimumX, minimumY, minimumZ, sizeX, sizeY, sizeZ, blocks);
        }
    }
}
