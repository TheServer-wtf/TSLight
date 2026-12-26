package com.mikemik44.light;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.Vector3;
import com.sk89q.worldedit.regions.Region;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

public class TSLightCommand implements TabExecutor {
	private final TSLight plugin;
    private final HashMap<UUID, SetupData> setupData = new HashMap<>();

	public TSLightCommand(TSLight plugin) {
		this.plugin = plugin;
	}

	@Override
    public boolean onCommand(CommandSender sender, @NotNull Command command, @NotNull String label, String[] args) {
        if(!sender.hasPermission("tslight.use") || !(sender instanceof Player player)){
            return true;
        }
        if(args.length == 0){
            player.sendMessage("Invalid number of args provided!");
            return false;
        }
        if(!setupData.containsKey(player.getUniqueId())){
            if(args[0].equalsIgnoreCase("reload")){
                plugin.reload();
                player.sendMessage("Successfully reloaded!");
                return true;
            }
            if(!args[0].equalsIgnoreCase("setup"))
                return true;
            setupData.put(player.getUniqueId(), new SetupData());
            player.sendMessage("- Entering LightZone setup mode -");
            player.sendMessage("Step 1: Please enter '<mode> <onTime> <offTime>' in this order as the arguments to this command!");
            player.sendMessage("For help, type in '/tslight help'");
            player.sendMessage("- To cancel this setup at any time, type in \"exit\" as the first argument -");
            return true;
        }
        if(args[0].equalsIgnoreCase("exit")){
            player.sendMessage("- Exiting LightZone setup mode -");
            player.sendMessage("All changes have been discarded!");
            setupData.remove(player.getUniqueId());
            return true;
        }
        SetupData data = setupData.get(player.getUniqueId());
        switch (data.currentStep){
            case 0 -> {
                if(args[0].equalsIgnoreCase("help")) {
                    player.sendMessage("Available modes:");
                    player.sendMessage("- \"on\" means it will be fully turned on (light level 15) when the given on time has been reached but will revert to normal state when the off time is reached.");
                    player.sendMessage("- \"off\" means it will turn off (light level 0) when the off time is reached, but will return to normal state when the on time is reached!");
                    player.sendMessage("- \"both\" means it will be fully on (light level 15) while its in the on time, but will be fully off (light level 0) when in the off time! (For example if on time is 6000 and off time is 12000 anything between these is turned on, outside of these is turned off)");
                    player.sendMessage("For the times, valid values include %s and any number between 0 and 24000".formatted(String.join(", ", Arrays.stream(Times.values()).map(t -> t.name().toLowerCase() + " (" + t.getTime() + ")").toList())));
                    player.sendMessage("Time values not between those numbers will be converted to fit inside those bounds.");
                    return true;
                }
                LightMode mode = LightMode.fromString(args[0]);
                if(mode == null) {
                    player.sendMessage("Invalid mode (%s) provided!".formatted(args[0]));
                    break;
                }
                int onTime;
                if(args[1].matches("[0-9]+")){
                    onTime = (int) Times.normalize(Integer.parseInt(args[1]));
                } else {
                    onTime = (int) Times.convertFromTimeToDay(args[1]);
                }
                if(onTime < 0) {
                    player.sendMessage("Invalid ON time (%s) provided!".formatted(args[1]));
                    break;
                }
                int offTime;
                if(args[2].matches("[0-9]+")){
                    offTime = (int) Times.normalize(Integer.parseInt(args[2]));
                } else {
                    offTime = (int) Times.convertFromTimeToDay(args[2]);
                }
                if(offTime < 0) {
                    player.sendMessage("Invalid OFF time (%s) provided!".formatted(args[2]));
                    break;
                }
                data.mode = mode;
                data.timeOn = onTime;
                data.timeOff = offTime;
                data.currentStep++;
                player.sendMessage("Mode set to \""+data.mode.name()+"\"");
                player.sendMessage("ON time set to \""+data.timeOn+"\"");
                player.sendMessage("OFF time set to \""+data.timeOff+"\"");
                player.sendMessage("- Current values stored, to return here, type in 'back' as the first argument -");
                player.sendMessage("Step 2: Enter min and max coordinates [x1 y1 z1 x2 y2 z2] or use WorldEdit to make a selection!");
                player.sendMessage("If you use WorldEdit, type in 'finish' as the first argument to finish the selection and save the LightZone!");
            }
            case 1 -> {
                if(args[0].equalsIgnoreCase("finish")){
                    com.sk89q.worldedit.entity.Player wep = BukkitAdapter.adapt(player);
                    LocalSession w = WorldEdit.getInstance().getSessionManager().get(wep);
                    try {
                        if(w == null){
                            throw new IncompleteRegionException();
                        }
                        Region r = w.getSelection(w.getSelectionWorld());
                        finishSetup(player, data, toVector(r.getMinimumPoint().toVector3()), toVector(r.getMaximumPoint().toVector3()));
                    } catch (IncompleteRegionException e) {
                        player.sendMessage("You must make a world edit selection to use this option, or provide two valid coordinates [x1 y1 z1 x2 y2 z2]!");
                    }
                } else {
                    if (args[0].equalsIgnoreCase("back")) {
                        data.mode = null;
                        data.timeOn = -1;
                        data.timeOff = -1;
                        data.currentStep = 0;
                        player.sendMessage("Returning to the previous step, all stored values have been discarded!");
                        break;
                    }
                    if(args.length < 6) {
                        player.sendMessage("Invalid number of arguments! Expected 6, only got %d".formatted(args.length));
                        break;
                    }
                    List<Integer> coords = Arrays.stream(args).map(this::toNumber).toList();
                    if (coords.contains(null)) {
                        player.sendMessage("Invalid coordinates (%s) entered!".formatted(String.join(" ", args)));
                        break;
                    }
                    finishSetup(player, data,
                            new Vector(coords.get(0), coords.get(1), coords.get(2)),
                            new Vector(coords.get(3), coords.get(4), coords.get(5)));
                }
            }
        }
        return true;
    }

    private Vector toVector(Vector3 loc) {
        return new Vector(loc.x(), loc.y(), loc.z());
    }

    private Integer toNumber(String num) {
        if (num.matches("-?[0-9]+")) {
            return Integer.parseInt(num);
        } else {
            return null;
        }
    }

    private void finishSetup(Player player, SetupData data, Vector min, Vector max) {
        LightZone lz = new LightZone(player.getWorld(),
                String.valueOf(plugin.getNextID()), data.mode.toInt(), data.timeOn, data.timeOff,
                min,
                max);
        setupData.remove(player.getUniqueId());
        plugin.addLightZone(lz);
        player.sendMessage("Added %d number of lights!".formatted(lz.getLightBlocks().size()));
        player.sendMessage("- Exiting LightZone setup mode -");
    }

	@Override
    public List<String> onTabComplete(CommandSender sender, @NotNull Command command, @NotNull String alias, String[] args) {
        if(!sender.hasPermission("tslight.use") || !(sender instanceof Player player)) {
            return List.of();
        }
        ArrayList<String> tabs = new ArrayList<>();
        if (setupData.containsKey(player.getUniqueId())){
            SetupData data = setupData.get(player.getUniqueId());
            if(data.currentStep == 0) {
                switch (args.length){
                    case 0, 1 -> {
                        tabs.addAll(List.of(
                                "exit",
                                "help"
                        ));
                        tabs.addAll(Arrays.stream(LightMode.values()).map(Enum::name).map(String::toLowerCase).toList());
                    }
                    case 2, 3 -> {
                        if(args[0].equalsIgnoreCase("exit") || args[0].equalsIgnoreCase("help")) {
                            break;
                        }
                        tabs.add(String.valueOf(Times.getWorldTime(player.getWorld())));
                        tabs.addAll(Arrays.stream(Times.values()).map(Enum::name).map(String::toLowerCase).toList());
                    }
                }
            } else {
                if(args.length <= 1) {
                    tabs.addAll(List.of(
                            "finish",
                            "back",
                            "exit"
                    ));
                }
                Location l = player.getLocation();
                switch (args.length) {
                    case 1, 4 -> tabs.add(String.valueOf(l.getBlockX()));
                    case 2, 5 -> tabs.add(String.valueOf(l.getBlockY()));
                    case 3, 6 -> tabs.add(String.valueOf(l.getBlockZ()));
                }
            }
        } else {
            tabs.addAll(List.of(
                    "setup",
                    "reload"
            ));
        }
        return tabs;
    }
}
