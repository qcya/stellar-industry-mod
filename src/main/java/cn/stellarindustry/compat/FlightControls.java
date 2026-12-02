package cn.stellarindustry.compat;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

@EventBusSubscriber(modid="fractalblock", value={Dist.CLIENT})
public final class FlightControls {
    private static final String MOUNT = "com.kodu16.vsie.content.controlseat.entity.ControlSeatMountEntity";
    private static final String WARP = "com.kodu16.vsie.content.controlseat.client.ControlSeatWarpSelectionScreen";
    private static final Set<String> SHARED = Set.of("key.swapOffhand", "key.playerlist", "key.wi_zoom.zoom", "key.modernui.zoom", "key.crawl", "webdisplays.key.toggle_mouse", "create.keyinfo.toolmenu", "create.keyinfo.toolbelt");
    private static final Map<KeyMapping, IKeyConflictContext> INSTALLED = new IdentityHashMap<KeyMapping, IKeyConflictContext>();

    private FlightControls() {
    }

    public static boolean seated() {
        LocalPlayer localPlayer = Minecraft.getInstance().player;
        return localPlayer != null && localPlayer.getVehicle() != null && localPlayer.getVehicle().getClass().getName().equals(MOUNT);
    }

    public static boolean flying() {
        return FlightControls.seated() && Minecraft.getInstance().screen == null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Pre pre) {
        FlightControls.install();
    }

    public static void install() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options == null || minecraft.options.keyMappings == null) {
            return;
        }
        for (KeyMapping keyMapping : minecraft.options.keyMappings) {
            if (INSTALLED.containsKey(keyMapping)) continue;
            String string = keyMapping.getName();
            IKeyConflictContext iKeyConflictContext = keyMapping.getKeyConflictContext();
            Object object = null;
            if (string.startsWith("key.vsie.") && !string.equals("key.vsie.authoring_wheel")) {
                object = new SeatContext(iKeyConflictContext, string.equals("key.vsie.warp"));
            } else if (string.equals("key.vsie.authoring_wheel") || SHARED.contains(string)) {
                object = new OutsideContext(iKeyConflictContext, keyMapping);
            }
            if (object == null) continue;
            keyMapping.setKeyConflictContext((IKeyConflictContext)object);
            INSTALLED.put(keyMapping, (IKeyConflictContext)object);
        }
    }

    public static final class SeatContext
    implements IKeyConflictContext {
        private final IKeyConflictContext original;
        private final boolean warp;

        SeatContext(IKeyConflictContext iKeyConflictContext, boolean bl) {
            this.original = iKeyConflictContext;
            this.warp = bl;
        }

        public boolean isActive() {
            Screen screen = Minecraft.getInstance().screen;
            return FlightControls.seated() && (screen == null || this.warp && screen.getClass().getName().equals(FlightControls.WARP)) && this.original.isActive();
        }

        public boolean conflicts(IKeyConflictContext iKeyConflictContext) {
            if (iKeyConflictContext instanceof OutsideContext) {
                return false;
            }
            return iKeyConflictContext instanceof SeatContext || this.original.conflicts(iKeyConflictContext) || iKeyConflictContext == KeyConflictContext.IN_GAME;
        }

        public String toString() {
            return this.warp ? "stellar:seat_or_warp" : "stellar:seat";
        }
    }

    public static final class OutsideContext
    implements IKeyConflictContext {
        private final IKeyConflictContext original;
        private final KeyMapping owner;

        OutsideContext(IKeyConflictContext iKeyConflictContext, KeyMapping keyMapping) {
            this.original = iKeyConflictContext;
            this.owner = keyMapping;
        }

        private boolean overlapsFlight() {
            if (this.owner.isUnbound()) {
                return false;
            }
            for (KeyMapping keyMapping : Minecraft.getInstance().options.keyMappings) {
                if (!keyMapping.getName().startsWith("key.vsie.") || keyMapping.getName().equals("key.vsie.authoring_wheel") || keyMapping.isUnbound() || !keyMapping.getKey().equals((Object)this.owner.getKey()) && (keyMapping.getKeyModifier() == KeyModifier.NONE || !keyMapping.getKeyModifier().matches(this.owner.getKey()))) continue;
                return true;
            }
            return false;
        }

        public boolean isActive() {
            return (!FlightControls.flying() || !this.overlapsFlight()) && this.original.isActive();
        }

        public boolean conflicts(IKeyConflictContext iKeyConflictContext) {
            IKeyConflictContext iKeyConflictContext2;
            if (iKeyConflictContext instanceof SeatContext) {
                return false;
            }
            if (iKeyConflictContext instanceof OutsideContext) {
                OutsideContext outsideContext = (OutsideContext)iKeyConflictContext;
                iKeyConflictContext2 = outsideContext.original;
            } else {
                iKeyConflictContext2 = iKeyConflictContext;
            }
            return this.original.conflicts(iKeyConflictContext2);
        }

        public String toString() {
            return "stellar:outside_flight(" + String.valueOf(this.original) + ")";
        }
    }
}

