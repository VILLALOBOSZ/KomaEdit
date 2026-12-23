package com.komainu.moxia.studio.tools.ui;

import com.komainu.moxia.studio.ui.StudioImage;

import java.util.List;

/** Los EXR de la carpeta de VDM del servidor, para la galería de voladizos de Estampar relieve. */
public interface VdmShelf {
    /** Sus nombres; uno con el nombre de uno de serie lo sustituye. */
    List<String> list();

    /** La miniatura, o {@code null} mientras llega (la pide si hace falta) o si no se puede leer. */
    StudioImage thumbnail(String name);

    /** Por qué no se puede leer, o {@code null}. */
    String problem(String name);

    /** Pide la lista; si se pidió hace nada y no se fuerza, no repite. */
    void refresh(boolean force);
}
