package rtx.kimiko.api.chat.commands.impl;

import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.NotNull;
import rtx.kimiko.api.chat.commands.Command;
import rtx.kimiko.api.chat.commands.CommandManager;
import rtx.kimiko.api.chat.commands.helpers.TabCompleteHelper;
import rtx.kimiko.utils.sounds.Sounds;
import rtx.kimiko.utils.storage.friend.FriendUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class FriendCommand extends Command {
    public FriendCommand() {
        super("friend", "Управление списком друзей: add / remove / list / clear", new String[]{"f", "friends"});
    }

    @Override
    public void execute(@NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            this.usage();
            return;
        }

        String prefix = CommandManager.Companion.get().getPrefix();
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add": {
                if (args.length < 2) {
                    this.logDirect("Укажите ник игрока: " + prefix + label + " add <ник>", Formatting.RED);
                    return;
                }
                String name = args[1];
                if (FriendUtils.isFriend(name)) {
                    this.logDirect("Игрок " + name + " уже в списке ваших друзей.", Formatting.YELLOW);
                    return;
                }
                FriendUtils.addFriendAndSave(name);
                Sounds.play("gui_click");
                this.logDirect("Игрок " + name + " успешно добавлен в друзья!", Formatting.GREEN);
                break;
            }
            case "del":
            case "remove":
            case "delete": {
                if (args.length < 2) {
                    this.logDirect("Укажите ник игрока: " + prefix + label + " remove <ник>", Formatting.RED);
                    return;
                }
                String name = args[1];
                if (!FriendUtils.isFriend(name)) {
                    this.logDirect("Игрок " + name + " не найден в списке друзей.", Formatting.RED);
                    return;
                }
                FriendUtils.removeFriendAndSave(name);
                Sounds.play("gui_click");
                this.logDirect("Игрок " + name + " удален из друзей.", Formatting.GREEN);
                break;
            }
            case "list": {
                List<String> list = FriendUtils.friends();
                if (list.isEmpty()) {
                    this.logDirect("Список друзей пуст.", Formatting.GRAY);
                    return;
                }
                this.logDirect("Список друзей (" + list.size() + "): " + String.join(", ", list), Formatting.AQUA);
                break;
            }
            case "clear": {
                FriendUtils.clearAndSave();
                Sounds.play("gui_click");
                this.logDirect("Список друзей очищен.", Formatting.GREEN);
                break;
            }
            default: {
                this.usage();
            }
        }
    }

    @Override
    @NotNull
    public Stream<String> tabComplete(@NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return new TabCompleteHelper()
                .append(new String[]{"add", "remove", "list", "clear"})
                .filterPrefix(args[0])
                .sortAlphabetically()
                .stream();
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("add")) {
                List<String> players = new ArrayList<>();
                if (this.mc.player != null && this.mc.player.networkHandler != null) {
                    for (PlayerListEntry entry : this.mc.player.networkHandler.getPlayerList()) {
                        if (entry.getProfile() != null && entry.getProfile().name() != null) {
                            String pName = entry.getProfile().name();
                            if (!FriendUtils.isFriend(pName)) {
                                players.add(pName);
                            }
                        }
                    }
                }
                return new TabCompleteHelper()
                    .append(players.toArray(new String[0]))
                    .filterPrefix(args[1])
                    .sortAlphabetically()
                    .stream();
            }
            if (sub.equals("remove") || sub.equals("del") || sub.equals("delete")) {
                List<String> friends = FriendUtils.friends();
                return new TabCompleteHelper()
                    .append(friends.toArray(new String[0]))
                    .filterPrefix(args[1])
                    .sortAlphabetically()
                    .stream();
            }
        }
        return Stream.empty();
    }

    @Override
    @NotNull
    public List<String> getLongDesc() {
        return List.of(
            "Управление списком друзей Kimiko",
            "",
            "Использование:",
            "> friend add <ник> - добавить игрока в друзья",
            "> friend remove <ник> - удалить из друзей",
            "> friend list - список всех друзей",
            "> friend clear - очистить всех друзей"
        );
    }
}
