package com.mcrpg.core.coin;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.*;

/** Immutable wallet value. Reward identities are server-only and saved with the balance. */
public record CoinState(int schemaVersion, long balance, Set<String> creditedKeys) {
    public static final int CURRENT_SCHEMA = 1;
    public CoinState {
        if (schemaVersion != CURRENT_SCHEMA) throw new IllegalArgumentException("Unsupported Coin schema: " + schemaVersion);
        requireAmount(balance);
        creditedKeys = Set.copyOf(creditedKeys);
        creditedKeys.forEach(CoinState::requireKey);
    }
    public static CoinState initial() { return new CoinState(CURRENT_SCHEMA, 0, Set.of()); }
    public static void requireAmount(long amount) {
        if (amount < 0) throw new IllegalArgumentException("Coin amount cannot be negative");
    }
    private static void requireKey(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("Coin credit key is required");
    }
    public CoinState add(long amount) {
        requireAmount(amount);
        try { return new CoinState(CURRENT_SCHEMA, Math.addExact(balance, amount), creditedKeys); }
        catch (ArithmeticException e) { throw new IllegalArgumentException("Coin balance would overflow", e); }
    }
    /** Empty means insufficient funds; invalid amounts throw. */
    public java.util.Optional<CoinState> spend(long amount) {
        requireAmount(amount);
        return amount > balance ? java.util.Optional.empty()
                : java.util.Optional.of(new CoinState(CURRENT_SCHEMA, balance - amount, creditedKeys));
    }
    public CoinState creditOnce(String key, long amount) {
        requireKey(key); requireAmount(amount);
        if (creditedKeys.contains(key)) return this;
        var added = add(amount);
        var keys = new HashSet<>(creditedKeys); keys.add(key);
        return new CoinState(CURRENT_SCHEMA, added.balance, keys);
    }
    public CompoundTag toTag() {
        var tag = new CompoundTag(); tag.putInt("version", schemaVersion); tag.putLong("balance", balance);
        var keys = new ListTag(); creditedKeys.stream().sorted().forEach(k -> keys.add(StringTag.valueOf(k)));
        tag.put("credited_keys", keys); return tag;
    }
    /** Exact NBT types: do not coerce malformed numbers or silently default missing fields. */
    public static CoinState fromTag(Tag raw) {
        if (!(raw instanceof CompoundTag tag) || !tag.contains("version", Tag.TAG_INT)
                || !tag.contains("balance", Tag.TAG_LONG) || !(tag.get("credited_keys") instanceof ListTag keys))
            throw new IllegalArgumentException("Malformed Coin state");
        var claims = new HashSet<String>();
        for (Tag entry : keys) {
            if (!(entry instanceof StringTag)) throw new IllegalArgumentException("Malformed Coin credit key");
            if (!claims.add(entry.getAsString())) throw new IllegalArgumentException("Duplicate Coin credit key");
        }
        return new CoinState(tag.getInt("version"), tag.getLong("balance"), claims);
    }
}
