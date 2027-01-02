package com.thecsdev.betterstats.api.registry;

import com.thecsdev.betterstats.BetterStats;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

import static com.thecsdev.betterstats.BetterStats.MOD_ID;
import static net.minecraft.resources.Identifier.fromNamespaceAndPath;

/**
 * {@link BetterStats}'s common-sided registries for adding features to the mod.
 * <p>
 * <b>Important note:</b><br>
 * These {@link Registry}s are <b>NOT</b> registered in the game's <b>ROOT</b>
 * {@link BuiltInRegistries#REGISTRY}! Avoid any and all operations that involve
 * the game's <b>ROOT</b> registry!
 * <p>
 * These {@link Registry}s are also <b>NOT</b> synchronized between the client
 * and server!
 */
public final class BRegistries
{
	// ==================================================
	private BRegistries() {}
	// ==================================================
	public static final void bootstrap() { /*invokes <clinit>*/ }
	static
	{
		//nothing here yet...
	}
	// ==================================================
	/**
	 * Creates an {@link Identifier} that uses {@link BetterStats#MOD_ID}
	 * as the "namespace".
	 * @param id The {@link Identifier#getPath()} value.
	 */
	public static final @ApiStatus.Internal @NotNull Identifier id(@NotNull String id) {
		return fromNamespaceAndPath(MOD_ID, Objects.requireNonNull(id));
	}
	// ==================================================
}
