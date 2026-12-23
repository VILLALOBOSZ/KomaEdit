package com.komainu.moxia.command;

import com.komainu.moxia.placement.PlacementSettings;
import com.komainu.moxia.placement.StructureSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code place}, {@code array} y {@code scatter} piden {@code komaedit.clipboard} cuando la estructura sale del
 * portapapeles o de un esquema. Se miraba el texto tal cual, y la estructura se lee sin comillas: con
 * {@code place "Cl"} se colocaba el portapapeles sin el permiso.
 */
class PlacementClipboardPermissionTest {
    @Test
    void quotingTheStructureDoesNotSkipThePermission() {
        for (PlacementSettings.Kind kind : PlacementSettings.Kind.values()) {
            for (String input : List.of("Cl", "\"Cl\"", "'Cl'", "\"Clipboard\" Aim", "\"Cl(O:C)\" Aim Constant",
                    "'portapapeles'", "Sc(N:arbol_.*)", "\"Sc(N:arbol)\"",
                    "'esquema(N:arbol)' -s 5,5,5")) {
                assertTrue(PlacementCommands.needsClipboard(kind, input), kind + " " + input);
            }
        }
    }

    @Test
    void whatIsAskedForIsWhatIsRead() {
        for (String input : List.of("Cl", "\"Cl\"", "Sc(N:a)", "'Sc(N:a)'", "Sh(S:Cone,P:stone)",
                "\"Sh(S:Cone,P:stone)\"", "Ic(P:stone)", "Bp(N:roca)", "Ex(E:=y*.5+.5,P:##Magma)")) {
            StructureSpec.Type type = StructureSpec.parse(PlacementSettings.parse(PlacementSettings.Kind.PLACE, input)
                    .structure()).type();
            assertEquals(type == StructureSpec.Type.CLIPBOARD || type == StructureSpec.Type.SCHEMATIC,
                    PlacementCommands.needsClipboard(PlacementSettings.Kind.PLACE, input), input);
        }
        assertFalse(PlacementCommands.needsClipboard(PlacementSettings.Kind.PLACE, "Sh(S:Cone,P:stone) Aim"));
    }
}
