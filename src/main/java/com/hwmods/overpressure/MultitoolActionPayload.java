package com.hwmods.overpressure;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record MultitoolActionPayload(InteractionHand hand, Action action) implements CustomPacketPayload {
    public enum Action {
        TOGGLE_DRILL,
        TOGGLE_SAW,
        CYCLE
    }

    public static final Type<MultitoolActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Overpressure.MODID, "multitool_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MultitoolActionPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeEnum(payload.hand);
                buffer.writeEnum(payload.action);
            },
            buffer -> new MultitoolActionPayload(
                    buffer.readEnum(InteractionHand.class),
                    buffer.readEnum(Action.class)));

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToServer(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (player.containerMenu instanceof DrillSettingsMenu menu
                    && (menu.hand != payload.hand || !menu.stillValid(player) || !menu.getCarried().isEmpty())) {
                return;
            }
            switch (payload.action) {
                case CYCLE -> PneumaticMultitoolItem.cycle(player, payload.hand);
                case TOGGLE_DRILL -> PneumaticMultitoolItem.toggle(
                        player, payload.hand, PneumaticMultitoolItem.Attachment.DRILL);
                case TOGGLE_SAW -> PneumaticMultitoolItem.toggle(
                        player, payload.hand, PneumaticMultitoolItem.Attachment.SAW);
            }
            if (payload.action == Action.TOGGLE_DRILL && player.containerMenu instanceof DrillSettingsMenu menu) {
                menu.loadDrill(player);
            }
        }));
    }

    static void openSettings(ServerPlayer player, InteractionHand hand) {
        var tool = player.getItemInHand(hand);
        var item = PneumaticMultitoolItem.from(tool);
        if (item == null) {
            return;
        }
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (id, inventory, owner) -> new DrillSettingsMenu(id, inventory, hand, item.tier().slots()),
                net.minecraft.network.chat.Component.translatable("screen.overpressure.multitool.title")), buffer -> {
            buffer.writeEnum(hand);
            buffer.writeVarInt(item.tier().slots());
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
