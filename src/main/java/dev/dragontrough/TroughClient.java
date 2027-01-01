package dev.dragontrough;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client-only setup, kept apart so a dedicated server never loads screen classes. */
final class TroughClient {
    static void register(IEventBus bus) {
        bus.addListener((RegisterMenuScreensEvent event) ->
                event.register(DragonTrough.TROUGH_MENU.get(), TroughScreen::new));
    }
}
