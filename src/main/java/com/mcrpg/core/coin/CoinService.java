package com.mcrpg.core.coin;

import com.mcrpg.core.mixin.DeathPlayerListAccess;
import java.nio.file.Path;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** Server-thread-only wallet boundary. Successful mutations are checked on disk, including credit identities. */
public final class CoinService {
    private CoinService() {}
    private static void serverThread(ServerPlayer p) {
        if (!p.server.isSameThread()) throw new IllegalStateException("Coin requires the server thread");
    }
    public static CoinState get(ServerPlayer p) { serverThread(p); return CoinState.fromTag(p.getData(CoinAttachment.WALLET)); }
    public static CoinState add(ServerPlayer p, long amount) { return change(p, state -> state.add(amount)); }
    /** False leaves wallet unchanged. Zero is valid; negative values throw. */
    public static boolean trySpend(ServerPlayer p, long amount) {
        var current = get(p); var next = current.spend(amount);
        if (next.isEmpty()) return false;
        change(p, state -> next.get()); return true;
    }
    /** False means already credited; validate inputs even on replay. */
    public static boolean creditOnce(ServerPlayer p, String key, long amount) {
        var current = get(p); var next = current.creditOnce(key, amount);
        if (next == current) return false;
        change(p, state -> next); return true;
    }
    private static CoinState change(ServerPlayer p, UnaryOperator<CoinState> operation) {
        var current = get(p); var next = operation.apply(current);
        if (current.equals(next)) return current;
        checkpoint(p);
        try {
            p.setData(CoinAttachment.WALLET, next.toTag()); checkpoint(p); return next;
        } catch (RuntimeException failure) {
            try { p.setData(CoinAttachment.WALLET, current.toTag()); checkpoint(p); }
            catch (RuntimeException rollback) { failure.addSuppressed(rollback); p.server.halt(false); }
            throw failure;
        }
    }
    /** Does not depend on death-recovery verification. Vanilla logs save failures, so verify the Coin NBT explicitly. */
    public static void checkpoint(ServerPlayer p) {
        get(p);
        Tag expected = p.getData(CoinAttachment.WALLET).copy();
        ((DeathPlayerListAccess) p.server.getPlayerList()).rpgcore$save(p);
        Path path = p.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(p.getStringUUID() + ".dat");
        try {
            var disk = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
            var actual = disk.getCompound("neoforge:attachments").get("rpgcore:coin_wallet");
            if (!expected.equals(actual) || !CoinState.fromTag(actual).equals(get(p)))
                throw new IllegalStateException("Coin state differs from saved playerdata");
        } catch (Exception e) { throw new IllegalStateException("Coin checkpoint failed; success denied", e); }
    }
}
