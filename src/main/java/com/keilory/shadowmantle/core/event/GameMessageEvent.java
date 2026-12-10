package com.keilory.shadowmantle.core.event;

import net.minecraft.text.Text;

/** A server-originated game message received by the local client. */
public record GameMessageEvent(Text message, boolean overlay) {
}
