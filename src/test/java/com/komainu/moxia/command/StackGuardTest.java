package com.komainu.moxia.command;

import com.komainu.moxia.preview.PreviewFlags;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Minecraft captura las excepciones de una orden, no un {@code StackOverflowError}: una orden escrita con miles de
 * niveles, o solo pedir sus sugerencias, paraba el servidor.
 */
class StackGuardTest {
    private static int depth(int level) {
        return depth(level + 1) + 1;
    }

    /** {@code raiz} con una orden y unas sugerencias que agotan la pila, y {@code alias} que lleva a ella. */
    private static CommandDispatcher<Object> tree() {
        CommandDispatcher<Object> own = new CommandDispatcher<>();
        CommandNode<Object> root = own.register(LiteralArgumentBuilder.literal("raiz")
                .then(LiteralArgumentBuilder.literal("bien").executes(context -> 7))
                .then(LiteralArgumentBuilder.literal("cerrada").requires(source -> false).executes(context -> 1))
                .then(LiteralArgumentBuilder.literal("honda").then(RequiredArgumentBuilder.argument("texto",
                                StringArgumentType.greedyString())
                        .suggests((context, builder) -> {
                            depth(0);
                            return builder.buildFuture();
                        })
                        .executes(context -> depth(0)))));
        own.register(LiteralArgumentBuilder.literal("alias").redirect(root));
        CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        StackGuard.move(own, dispatcher);
        return dispatcher;
    }

    @Test
    void aCommandThatRunsOutOfStackFailsLikeAnyOther() throws CommandSyntaxException {
        CommandDispatcher<Object> dispatcher = tree();
        Object source = new Object();
        for (String root : List.of("raiz", "alias")) {
            CommandSyntaxException refused = assertThrows(CommandSyntaxException.class,
                    () -> dispatcher.execute(root + " honda ((((", source));
            assertTrue(refused.getMessage().contains("demasiado anidada"), refused.getMessage());
            assertEquals(7, dispatcher.execute(root + " bien", source), "lo demás funciona igual");
            assertThrows(CommandSyntaxException.class, () -> dispatcher.execute(root + " cerrada", source),
                    "los permisos siguen puestos");
        }
    }

    @Test
    void suggestionsThatRunOutOfStackAreJustEmpty() {
        CommandDispatcher<Object> dispatcher = tree();
        for (String root : List.of("raiz", "alias")) {
            Suggestions suggestions = dispatcher.getCompletionSuggestions(
                    dispatcher.parse(root + " honda ((((", new Object())).join();
            assertTrue(suggestions.isEmpty());
        }
    }

    /**
     * {@code envejecer 60 -v 30} usa {@code -v} con otro sentido, y eso se decide por la ruta de la orden: tiene que ser
     * la misma con la guarda puesta, se escriba la orden con su nombre o con el alias.
     */
    @Test
    void theOrdersThatHaveTheirOwnShortFlagKeepIt() throws CommandSyntaxException {
        CommandDispatcher<Object> own = new CommandDispatcher<>();
        List<String> ran = new ArrayList<>();
        CommandNode<Object> root = own.register(LiteralArgumentBuilder.literal("raiz")
                .then(LiteralArgumentBuilder.literal("envejecer").then(RequiredArgumentBuilder.argument("texto",
                        StringArgumentType.greedyString()).executes(context -> {
                            ran.add(StringArgumentType.getString(context, "texto"));
                            return 1;
                        }))));
        own.register(LiteralArgumentBuilder.literal("alias").redirect(root));
        List<List<String>> asked = new ArrayList<>();
        PreviewFlags.install(own, root, new PreviewFlags.Hooks<>() {
            @Override
            public UUID player(Object source) {
                return null;
            }

            @Override
            public boolean eligible(List<String> path) {
                return true;
            }

            @Override
            public boolean shortFlagTaken(List<String> path) {
                asked.add(path);
                return path.getFirst().equals("envejecer");
            }
        });
        CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        StackGuard.move(own, dispatcher);

        dispatcher.execute("raiz envejecer 60 -v 30", new Object());
        dispatcher.execute("alias envejecer 60 -v 30", new Object());

        List<String> path = List.of("envejecer", "60", "-v", "30");
        assertEquals(List.of(path, path), asked);
        assertEquals(List.of("60 -v 30", "60 -v 30"), ran);
    }

    /** Las órdenes de KomaEdit pasan todas por la guarda, también las que se registran en otra clase. */
    @Test
    void theWholeKomaEditTreeIsGuarded() {
        CommandDispatcher<ServerCommandSource> dispatcher = new OpenCommandTree().dispatcher;
        List<String> bare = new ArrayList<>();
        Set<CommandNode<ServerCommandSource>> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (CommandNode<ServerCommandSource> node : dispatcher.getRoot().getChildren()) {
            unguarded(node, node.getName(), seen, bare);
        }
        assertTrue(seen.size() > 500, "es el árbol entero: " + seen.size());
        assertEquals(List.of(), bare);
    }

    /** Rehacer el árbol no pierde ni cambia nada: los mismos nodos, permisos, alias y órdenes. */
    @Test
    void theGuardedTreeIsTheSameTree() {
        CommandDispatcher<ServerCommandSource> bare = new CommandDispatcher<>();
        MoxiaCommands.registerTree(bare);
        CommandDispatcher<ServerCommandSource> guarded = new CommandDispatcher<>();
        MoxiaCommands.register(guarded);
        List<String> expected = new ArrayList<>();
        List<String> found = new ArrayList<>();
        bare.getRoot().getChildren().forEach(node -> describe(node, "", expected));
        guarded.getRoot().getChildren().forEach(node -> describe(node, "", found));
        assertTrue(expected.size() > 1_000, "es el árbol entero: " + expected.size());
        assertEquals(expected, found);
        assertSame(guarded.getRoot().getChild("komaedit"), guarded.getRoot().getChild("ke").getRedirect());
    }

    private static void describe(CommandNode<ServerCommandSource> node, String parent, List<String> into) {
        String path = parent + " " + node.getUsageText();
        into.add(path + (node.getCommand() == null ? "" : " !")
                + (node.getRedirect() == null ? "" : " → " + node.getRedirect().getName())
                + " " + System.identityHashCode(node.getRequirement().getClass()));
        node.getChildren().forEach(child -> describe(child, path, into));
    }

    private static void unguarded(CommandNode<ServerCommandSource> node, String path,
                                  Set<CommandNode<ServerCommandSource>> seen, List<String> bare) {
        if (!seen.add(node)) {
            return;
        }
        if (node.getCommand() != null && !StackGuard.guards(node.getCommand())) {
            bare.add(path);
        }
        if (node instanceof ArgumentCommandNode<ServerCommandSource, ?> argument
                && argument.getCustomSuggestions() != null && !StackGuard.guards(argument.getCustomSuggestions())) {
            bare.add(path + " (sugerencias)");
        }
        if (node.getRedirect() != null) {
            unguarded(node.getRedirect(), path + " →", seen, bare);
        }
        for (CommandNode<ServerCommandSource> child : node.getChildren()) {
            unguarded(child, path + " " + child.getName(), seen, bare);
        }
    }
}
