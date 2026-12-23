package com.komainu.moxia.command;

import com.komainu.moxia.studio.net.ButtonCommands;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Una orden de KomaEdit que agota la pila falla como cualquier otra en vez de parar el servidor. Minecraft captura las
 * excepciones de las órdenes y de sus sugerencias, pero un {@link StackOverflowError} no lo es: una máscara con miles
 * de {@code !} o una expresión con miles de paréntesis lo tumbaba entero. Las 256 letras del chat no lo evitan: ese
 * tope lo pone el cliente y uno modificado manda 32 000, también solo para pedir sugerencias.
 *
 * <p>Los botones del Studio y la vista previa en vivo tienen su propia red ({@link ButtonCommands#withinStack}); esta
 * es la del árbol entero, lo mande quien lo mande.</p>
 */
final class StackGuard {
    private static final SimpleCommandExceptionType TOO_DEEP = new SimpleCommandExceptionType(
            new LiteralMessage("KomaEdit: " + ButtonCommands.TOO_DEEP));

    private StackGuard() {
    }

    /**
     * Pasa las órdenes de {@code from} a {@code to} con la guarda puesta en cada una. Un nodo de Brigadier no deja
     * cambiar sus sugerencias, así que se rehace el árbol: permisos, alias y argumentos quedan como estaban.
     */
    static <S> void move(CommandDispatcher<S> from, CommandDispatcher<S> to) {
        Map<CommandNode<S>, CommandNode<S>> done = new IdentityHashMap<>();
        for (CommandNode<S> node : List.copyOf(from.getRoot().getChildren())) {
            to.getRoot().addChild(guarded(node, done));
        }
    }

    /** Si una orden o unas sugerencias llevan la guarda. */
    static boolean guards(Object part) {
        return part instanceof GuardedCommand<?> || part instanceof GuardedSuggestions<?>;
    }

    private static <S> CommandNode<S> guarded(CommandNode<S> node, Map<CommandNode<S>, CommandNode<S>> done) {
        CommandNode<S> known = done.get(node);
        if (known != null) {
            return known;
        }
        ArgumentBuilder<S, ?> builder = node instanceof ArgumentCommandNode<S, ?> argument
                ? argument(argument) : node.createBuilder();
        if (node.getCommand() != null) {
            builder.executes(new GuardedCommand<>(node.getCommand()));
        }
        if (node.getRedirect() != null) {
            // Un alias («ke», «ruta») lleva a otra rama del mismo árbol: tiene que ser la rama con la guarda.
            builder.forward(guarded(node.getRedirect(), done), node.getRedirectModifier(), node.isFork());
        }
        for (CommandNode<S> child : node.getChildren()) {
            builder.then(guarded(child, done));
        }
        CommandNode<S> result = builder.build();
        done.put(node, result);
        return result;
    }

    private static <S, T> RequiredArgumentBuilder<S, T> argument(ArgumentCommandNode<S, T> node) {
        RequiredArgumentBuilder<S, T> builder = node.createBuilder();
        return node.getCustomSuggestions() == null ? builder
                : builder.suggests(new GuardedSuggestions<>(node.getCustomSuggestions()));
    }

    private record GuardedCommand<S>(Command<S> command) implements Command<S> {
        @Override
        public int run(CommandContext<S> context) throws CommandSyntaxException {
            try {
                return command.run(context);
            } catch (StackOverflowError error) {
                throw TOO_DEEP.create();
            }
        }
    }

    private record GuardedSuggestions<S>(SuggestionProvider<S> provider) implements SuggestionProvider<S> {
        @Override
        public CompletableFuture<Suggestions> getSuggestions(CommandContext<S> context, SuggestionsBuilder builder)
                throws CommandSyntaxException {
            try {
                return provider.getSuggestions(context, builder);
            } catch (StackOverflowError error) {
                return Suggestions.empty();
            }
        }
    }
}
