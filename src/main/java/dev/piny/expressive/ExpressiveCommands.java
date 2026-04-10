package dev.piny.expressive;

import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import kr.toxicity.model.api.bukkit.BetterModelBukkit;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.platform.PlatformPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;

@SuppressWarnings("UnstableApiUsage")
public class ExpressiveCommands {
    public static ArrayList<String> emoteOverrides = new ArrayList<>();

    public ArrayList<String> getEmotes() {
        return emoteOverrides; // Couldn't figure out why ModelManager#model always returns null.
//        ArrayList<String> emotes = new ArrayList<>();
//        BetterModelBukkit.platform().modelManager().model("steve").animations().keySet().forEach(emote -> {
//            if (!emoteOverrides.contains(emote)) {
//                emotes.add(emote);
//            }
//        });
//
//        return emotes;
    }

    public ExpressiveCommands() {
        Expressive.getInstance().getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, commands -> {
            commands.registrar().register(Commands.literal("expressive")
                    .then(Commands.literal("dialog")
                            .then(Commands.literal("play")
                                    .executes(context -> {
                                        Dialog dialog = Dialog.create(builder -> builder.empty()
                                                .base(DialogBase.builder(Component.text("Emotes")).build())
                                                .type(DialogType.multiAction(
                                                        getEmotes().stream().map(emote -> ActionButton.builder(Component.text(emote))
                                                                .tooltip(Component.text("Play the " + emote + " emote"))
                                                                .action(DialogAction.customClick(Key.key("expressive", "emote/" + emote), null))
                                                                .build()
                                                        ).toList()
                                                ).build())
                                        );

                                        if (context.getSource().getExecutor() instanceof Player player) {
                                            player.showDialog(dialog);
                                        }

                                        return 1;
                                    })
                            )
                    )
                    .then(Commands.literal("stop")
                            .executes(context -> {
                                if (context.getSource().getExecutor() instanceof Player player) {
                                    PlatformPlayer p = BukkitAdapter.adapt(player);
                                    BetterModelBukkit.platform().modelManager().animate(p, "expressive", "_blank");
                                }

                                return 1;
                            })
                    )
                    .then(Commands.literal("reload")
                          .executes(context -> {
                                Expressive.getInstance().reloadConfig();
                                CommandSender sender = context.getSource().getSender();
                                sender.sendRichMessage("<yellow>[1/4] Reloading config...");
                                emoteOverrides = (ArrayList<String>) Expressive.getInstance().getConfig().getStringList("emotes");
                                sender.sendRichMessage("<yellow>[2/4] %s emotes loaded from config".formatted(emoteOverrides.size()));
                                sender.sendRichMessage("<yellow>[3/4] Copying expressive.bbmodel to BetterModel's players directory...");
                                try {
                                    var pluginModelFile = Expressive.getInstance().getModelFile();
                                    if (!pluginModelFile.exists()) {
                                        sender.sendRichMessage("<red>expressive.bbmodel not found in plugin folder");
                                        return 1;
                                    }
                                    var betterModelTarget = Expressive.getInstance().getDataFolder().getParentFile().toPath().resolve("BetterModel/players/expressive.bbmodel");
                                    Files.copy(pluginModelFile.toPath(), betterModelTarget, StandardCopyOption.REPLACE_EXISTING);
                                } catch (Exception e) {
                                    sender.sendRichMessage("<red>Failed to copy expressive.bbmodel: " + e.getMessage());
                                    return 1;
                                }
                                sender.sendRichMessage("<yellow>[4/4] Reloading BetterModel...");
                                Bukkit.dispatchCommand(sender, "bm reload"); // I'm sure there's a better way to do this.
                                return 1;
                          })
                    )
                    .build()
            );
        });
    }
}
