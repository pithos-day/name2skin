package day.pithos.name2skin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /name2skin の構文と補完。 */
final class SkinCommand {

    private static final String PERMISSION = "name2skin.admin";
    private static final String PLAYER = "player";
    private static final String SOURCE = "source";

    private final Name2SkinPlugin plugin;

    SkinCommand(Name2SkinPlugin plugin) {
        this.plugin = plugin;
    }

    LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("name2skin")
                .requires(source -> source.getSender().hasPermission(PERMISSION))
                .then(Commands.literal("set")
                        .then(Commands.argument(PLAYER, StringArgumentType.word())
                                .suggests((context, builder) -> suggest(builder, onlineNames()))
                                // URL の「:」や「/」を引用符なしで書けるように、残り全体を受け取る
                                .then(Commands.argument(SOURCE, StringArgumentType.greedyString())
                                        .suggests((context, builder) -> suggestSource(builder))
                                        .executes(this::set))))
                .then(Commands.literal("remove")
                        .then(Commands.argument(PLAYER, StringArgumentType.word())
                                .suggests((context, builder) -> suggest(builder, plugin.skins().names()))
                                .executes(this::remove)))
                .then(Commands.literal("reload").executes(this::reload))
                .build();
    }

    private int set(CommandContext<CommandSourceStack> context) {
        plugin.setSkin(sender(context), player(context), StringArgumentType.getString(context, SOURCE));
        return Command.SINGLE_SUCCESS;
    }

    private int remove(CommandContext<CommandSourceStack> context) {
        plugin.removeSkin(sender(context), player(context));
        return Command.SINGLE_SUCCESS;
    }

    private int reload(CommandContext<CommandSourceStack> context) {
        plugin.reload(sender(context));
        return Command.SINGLE_SUCCESS;
    }

    private static CommandSender sender(CommandContext<CommandSourceStack> context) {
        return context.getSource().getSender();
    }

    private static String player(CommandContext<CommandSourceStack> context) {
        return StringArgumentType.getString(context, PLAYER);
    }

    private List<String> onlineNames() {
        return plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList();
    }

    /** ファイル名か URL の後に空白があれば腕の太さを、なければファイル名を補完する。 */
    private CompletableFuture<Suggestions> suggestSource(SuggestionsBuilder builder) {
        String remaining = builder.getRemaining();
        int lastSpace = remaining.lastIndexOf(' ');
        String target = remaining.substring(0, Math.max(lastSpace, 0)).toLowerCase(Locale.ROOT);
        if (target.endsWith(".png") || target.startsWith("http")) {
            return suggest(builder.createOffset(builder.getStart() + lastSpace + 1),
                    List.of(Variant.SLIM.id(), Variant.CLASSIC.id()));
        }
        try {
            return suggest(builder, plugin.images().fileNames());
        } catch (IOException e) {
            return builder.buildFuture();
        }
    }

    private static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder, Collection<String> candidates) {
        String typed = builder.getRemainingLowerCase();
        candidates.stream()
                .filter(candidate -> candidate.toLowerCase(Locale.ROOT).startsWith(typed))
                .forEach(builder::suggest);
        return builder.buildFuture();
    }
}
