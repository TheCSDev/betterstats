package com.thecsdev.betterstats.api.mcbs.controller.tab;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.thecsdev.betterstats.api.mcbs.controller.McbsEditor;
import com.thecsdev.betterstats.api.mcbs.model.McbsFile;
import com.thecsdev.betterstats.api.mcbs.model.McbsStats;
import com.thecsdev.betterstats.api.mcbs.model.goal.McbsGoal;
import com.thecsdev.betterstats.api.mcbs.view.statsview.StatsView;
import com.thecsdev.betterstats.resource.BLanguage;
import com.thecsdev.commonmc.api.client.stats.LocalPlayerStatsProvider;
import com.thecsdev.commonmc.api.stats.IStatsProvider;
import io.netty.util.internal.UnstableApi;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;

import static com.thecsdev.betterstats.api.mcbs.view.statsview.StatsViewUtils.FID_STATSVIEW;
import static com.thecsdev.commonmc.resource.TComponent.head;
import static net.minecraft.network.chat.Component.literal;
import static org.apache.commons.io.FilenameUtils.getExtension;

/**
 * This {@link Class} serves as the controller component in the MVC architecture.
 * Its job is to represent a "tab" in a given {@link McbsEditor}, that manages
 * interactions and operations related to a specific {@link McbsFile} instance.
 */
public final class McbsEditorFileTab extends McbsEditorTab
{
	// ================================================== ==================================================
	//                                  McbsEditorFileTab IMPLEMENTATION
	// ================================================== ==================================================
	/**
	 * "Special" {@link McbsEditorTab} instance, specifically for interfacing with
	 * {@link LocalPlayerStatsProvider} data.
	 */
	@ApiStatus.Internal
	public static final McbsEditorFileTab LOCALPLAYER = new McbsEditorFileTab(new McbsFile());
	// ==================================================
	private final @NotNull  McbsFile                  mcbsFile;
	// --------------------------------------------------
	private final @NotNull  ReadOnlyStats             _roStats;
	private final @NotNull  Map<Identifier, McbsGoal> _roGoals;
	private final @NotNull  StatsView.Filters         _statFilters = new Filters();
	private       @Nullable Path                      _lastSaveFile;
	// --------------------------------------------------
	private                 long                      filterEditCount = Long.MIN_VALUE;
	// ==================================================
	public McbsEditorFileTab(@NotNull McbsFile mcbsFile) throws NullPointerException {
		this.mcbsFile = Objects.requireNonNull(mcbsFile);
		this._roStats = new ReadOnlyStats(mcbsFile.getStats());
		this._roGoals = Collections.unmodifiableMap(mcbsFile.getGoals());
	}
	public McbsEditorFileTab(@NotNull Path path) throws NullPointerException, IOException {
		this(new McbsFile());
		loadFrom(Objects.requireNonNull(path));
	}
	// ==================================================
	//this prevents duplicate tab instances targeting the same file:
	public final @Override int hashCode() { return Objects.hash(this.mcbsFile); }
	public final @Override boolean equals(@Nullable Object obj) {
		if(obj == this) return true;
		if(obj == null || obj.getClass() != getClass()) return false;
		return Objects.equals(((McbsEditorFileTab)obj).mcbsFile, this.mcbsFile);
	}
	// ==================================================
	public final @Override @NotNull Component getDisplayName()
	{
		//display name for local player's statistics
		if(this == LOCALPLAYER) {
			final var playerName = Optional.ofNullable(Minecraft.getInstance().player)
					.map(p -> p.nameAndId().name())
					.orElse("Steve");
			return head(playerName).append(" ").append(BLanguage.gui_menubar_view_localPlayerStats());
		}

		//display name for statistics from a saved file
		else if(this._lastSaveFile != null)
			return head("Steve").append(" ").append(literal(this._lastSaveFile.getFileName().toString()));

			//display name for an anonymous instance of statistics
		else
			return head("Steve").append(" ").append(literal(getClass().getSimpleName() + "@" + hashCode()));
	}
	// --------------------------------------------------
	/**
	 * Returns the raw unfiltered {@link McbsFile} instance this MVC controller
	 * controls.
	 * <p>
	 * It is generally recommended not to manually write data in there such that
	 * it bypasses this controller. Use this for read-only operations only.
	 * <p>
	 * If you <b>really</b> must write, call {@link #addEditCount()} afterward.
	 */
	public final @UnstableApi @NotNull McbsFile getMcbsFile() { return this.mcbsFile; }

	/**
	 * Returns an {@link IStatsProvider} view of the {@link McbsStats} instance
	 * this {@link McbsEditorFileTab} is managing.
	 * <p>
	 * <b><u>Important API note:</u></b><br>
	 * Intended to be <b>read-only</b>! Attempts to set stat values may and
	 * will {@code throw}!
	 */
	public final @NotNull IStatsProvider getStats() { return this._roStats; }

	/**
	 * Returns a {@link Map} view of the {@link McbsGoal} instances this
	 * {@link McbsEditorFileTab} is managing.
	 * <p>
	 * <b><u>Important API note:</u></b><br>
	 * Intended to be <b>read-only</b>! Attempts to modify the map (e.g.
	 * adding/removing goals) will {@code throw}!
	 */
	public final @NotNull Map<Identifier, McbsGoal> getGoals() { return this._roGoals; }
	// ==================================================
	/**
	 * Returns the {@link StatsView} instance that is currently selected for
	 * this {@link McbsEditorFileTab}.
	 */
	public final @NotNull StatsView getCurrentView() {
		return this._statFilters.getProperty(StatsView.class, FID_STATSVIEW, StatsView.getDefault());
	}

	/**
	 * Sets the {@link StatsView} instance that is currently selected for
	 * this {@link McbsEditorFileTab}.
	 * @param view The {@link StatsView} to be set as current.
	 * @throws NullPointerException If an argument is {@code null}.
	 */
	public final void setCurrentView(@NotNull StatsView view) throws NullPointerException {
		Objects.requireNonNull(view);
		this._statFilters.setProperty(StatsView.class, FID_STATSVIEW, view);
		addEditCount();
	}
	// --------------------------------------------------
	/**
	 * Returns the {@link StatsView.Filters} instance that is used for this
	 * {@link McbsEditorFileTab}. These filters tell {@link StatsView}s which
	 * stats are to be shown on screen.
	 */
	public final @NotNull StatsView.Filters getStatFilters() { return this._statFilters; }
	// --------------------------------------------------
	/**
	 * Puts an {@link McbsGoal} into {@link McbsFile#getGoals()}.
	 * @param goal The {@link McbsGoal} to add.
	 * @throws NullPointerException If the argument is {@code null}.
	 */
	public final void putGoal(@NotNull McbsGoal goal) throws NullPointerException
	{
		//do nothing if goal is already added
		final var goals = this.mcbsFile.getGoals();
		if(goals.containsValue(Objects.requireNonNull(goal))) return;
		//construct default id based on current time
		final var id = Identifier.withDefaultNamespace("generated/" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmssSSS_n")));
		//put goal and increment edit count
		putGoal(id, goal);
	}

	/**
	 * Puts an {@link McbsGoal} into {@link McbsFile#getGoals()} with a specific
	 * {@link Identifier} key.
	 * @param id The {@link Identifier} key to associate with the goal.
	 * @param goal The {@link McbsGoal} to add.
	 * @throws NullPointerException If an argument is {@code null}.
	 */
	public final void putGoal(@NotNull Identifier id, @NotNull McbsGoal goal)
			throws NullPointerException {
		final var goals = this.mcbsFile.getGoals();
		goals.put(id, Objects.requireNonNull(goal));
		addEditCount();
	}

	/**
	 * Removes an {@link McbsGoal} from the {@link McbsFile}.
	 * @param goal The {@link McbsGoal} to remove.
	 * @return {@code true} if the goal was removed, or {@code false} if the
	 *         {@link McbsFile} did not contain the specified goal.
	 * @throws NullPointerException If the argument is {@code null}.
	 */
	public final boolean removeGoal(@NotNull McbsGoal goal) throws NullPointerException {
		Objects.requireNonNull(goal);
		try { return this.mcbsFile.getGoals().values().remove(goal); }
		finally { addEditCount(); }
	}

	/**
	 * Removes an {@link McbsGoal} from the {@link McbsFile}.
	 * @param id The {@link Identifier} key of the {@link McbsGoal} to remove.
	 * @return {@code true} if the goal was removed, or {@code false} if the
	 *         {@link McbsFile} did not contain a goal with the specified id.
	 * @throws NullPointerException If the argument is {@code null}.
	 */
	@SuppressWarnings("RedundantCollectionOperation") //sometimes, IDE is stupid
	public final boolean removeGoal(@NotNull Identifier id) throws NullPointerException {
		Objects.requireNonNull(id);
		try { return this.mcbsFile.getGoals().keySet().remove(id); }
		finally { addEditCount(); }
	}
	// ==================================================
	/**
	 * Returns the total number of edits to {@code Filters} made via
	 * {@link #getStatFilters()}. This value increments each time a change occurs.
	 * <p>
	 * This can be used to track filter changes and determine if this tab's filters
	 * have been modified since they were last checked.
	 * @since 5.10.0
	 */
	public final long getFilterEditCount() { return this.filterEditCount; }

	/**
	 * Increments the {@link #getFilterEditCount()} value by {@code 1}.
	 * <p>
	 * This method is to be automatically invoked whenever a modification occurs
	 * within {@link #getStatFilters()}.
	 * @since 5.10.0
	 * @see #getFilterEditCount()
	 */
	public final void addFilterEditCount() { this.filterEditCount++; }
	// ==================================================
	/**
	 * Saves the {@link McbsFile} data of this {@link McbsEditorFileTab} to the
	 * specified file.
	 * @param file The file to save the data to.
	 * @throws NullPointerException If the argument is {@code null}.
	 * @throws IllegalArgumentException If the {@link File}'s extension-name is unsupported.
	 * @throws IOException If an I/O error occurs during {@link File} writing.
	 * @apiNote Supports {@code .json} and {@code .nbt} {@link File}s only.
	 */
	public final void saveAs(@NotNull Path file)
			throws NullPointerException, IllegalArgumentException, IOException
	{
		//not null requirements
		Objects.requireNonNull(file);

		//save to file
		final var extname = getExtension(file.toString()).toLowerCase(Locale.ROOT);
		switch (extname) {
			case "json": saveAsJson(file); break;
			case "nbt": saveAsNbt(file); break;
			default: throw new IllegalArgumentException("Unsupported extname: " + extname);
		}

		//if successful (no io-exceptions), set the last saved file
		this._lastSaveFile = file;
	}

	@ApiStatus.Internal
	private final void saveAsJson(@NotNull Path file) throws IOException
	{
		try
		{
			//create parent directories if needed
			final var parent = file.getParent();
			if(parent != null) Files.createDirectories(parent);

			//encode the mcbs file to json
			final var json = McbsFile.CODEC.encodeStart(JsonOps.INSTANCE, this.mcbsFile).getOrThrow();

			//save to file
			try (final var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				new Gson().toJson(json, writer);
			}
		}
		catch (IOException ioe) { throw ioe; }
		catch (Exception e) { throw new IOException("Failed to save JSON file: " + file, e); }
	}

	@ApiStatus.Internal
	private final void saveAsNbt(@NotNull Path file) throws IOException
	{
		try
		{
			//create parent directories if needed
			final var parent = file.getParent();
			if(parent != null) Files.createDirectories(parent);

			//encode the mcbs file to nbt
			final var nbt = McbsFile.CODEC.encodeStart(NbtOps.INSTANCE, this.mcbsFile)
					.getOrThrow().asCompound().orElseThrow();

			//save to file
			try (final var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
				NbtIo.write(nbt, out);
			}
		}
		catch (IOException ioe) { throw ioe; }
		catch (Exception e) { throw new IOException("Failed to save NBT file: " + file, e); }
	}
	// --------------------------------------------------
	/**
	 * Loads the {@link McbsFile} data from the specified file into this
	 * {@link McbsEditorFileTab}'s {@link McbsFile} instance.
	 * <p>
	 * <b>This overrides existing {@link McbsFile} data!</b>
	 * @param file The file to load the data from.
	 * @throws NullPointerException If an argument is {@code null}.
	 * @throws IllegalArgumentException If the {@link File}'s extension-name is unsupported.
	 * @throws IOException If an I/O error occurs during {@link File} reading.
	 * @apiNote Supports {@code .json} and {@code .nbt} {@link File}s only.
	 */
	public final void loadFrom(@NotNull Path file)
			throws NullPointerException, IllegalArgumentException, IOException
	{
		//not null requirements
		Objects.requireNonNull(file);

		//load from file
		final var extname = getExtension(file.toString()).toLowerCase(Locale.ROOT);
		switch (extname) {
			case "json": loadFromJson(file); break;
			case "nbt": loadFromNbt(file); break;
			default: throw new IllegalArgumentException("Unsupported extname: " + extname);
		}

		//if successful (no io-exceptions), add edit count and set the last saved file
		addEditCount();
		this._lastSaveFile = file;
	}

	@ApiStatus.Internal
	private final void loadFromJson(@NotNull Path file) throws IOException
	{
		//check if file doesn't exist
		if(!Files.exists(file))
			throw new NoSuchFileException(file.toString());

		//read and load from file
		try (final var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8))
		{
			final var json   = JsonParser.parseReader(reader);
			final var loaded = McbsFile.CODEC.decode(JsonOps.INSTANCE, json).getOrThrow().getFirst();
			this.mcbsFile.reloadFrom(loaded);
		}
		catch (IllegalStateException ignored) { throw new IOException("Failed to parse JSON file: " + file); }
		catch (IOException ioe) { throw ioe; }
		catch (Exception e) { throw new IOException("Failed to load JSON file: " + file, e); }
	}

	@ApiStatus.Internal
	private final void loadFromNbt(@NotNull Path file) throws IOException
	{
		try (final var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file))))
		{
			final var nbt    = NbtIo.read(in);
			final var loaded = McbsFile.CODEC.decode(NbtOps.INSTANCE, nbt).getOrThrow().getFirst();
			this.mcbsFile.reloadFrom(loaded);
		}
		catch (IllegalStateException ignored) { throw new IOException("Failed to parse NBT file: " + file); }
		catch (IOException ioe) { throw ioe; }
		catch (Exception e) { throw new IOException("Failed to load NBT file: " + file, e); }
	}
	// --------------------------------------------------
	/**
	 * Loads the {@link McbsStats} data from the specified {@link IStatsProvider}
	 * into this {@link McbsEditorFileTab}'s {@link McbsFile} instance.
	 * <p>
	 * Specifically, calls {@link McbsStats#clearAndAddAll(IStatsProvider)}.
	 * <p>
	 * <b>This overrides existing {@link McbsStats} data!</b>
	 * @param statsProvider The {@link IStatsProvider} to load the data from.
	 * @throws NullPointerException If an argument is {@code null}.
	 */
	public final void loadStatsFrom(@NotNull IStatsProvider statsProvider) throws NullPointerException {
		Objects.requireNonNull(statsProvider);
		this.mcbsFile.getStats().clearAndAddAll(statsProvider);
		addEditCount();
	}
	// ================================================== ==================================================
	//                                            Filters IMPLEMENTATION
	// ================================================== ==================================================
	/**
	 * {@link StatsView.Filters} implementation that calls {@link #addEditCount()}
	 * automatically whenever changes are made.
	 */
	private final @ApiStatus.Internal class Filters extends StatsView.Filters
	{
		// ==================================================
		public final @Override Object put(Identifier key, Object value) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.put(key, value);
		}
		public void putAll(Map<? extends Identifier, ?> m) {
			McbsEditorFileTab.this.addFilterEditCount();
			super.putAll(m);
		}
		public Object putIfAbsent(Identifier key, Object value) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.putIfAbsent(key, value);
		}
		// ==================================================
		public Object computeIfAbsent(Identifier key, Function<? super Identifier, ?> mappingFunction) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.computeIfAbsent(key, mappingFunction);
		}
		public Object computeIfPresent(Identifier key, BiFunction<? super Identifier, ? super Object, ?> remappingFunction) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.computeIfPresent(key, remappingFunction);
		}
		public Object compute(Identifier key, BiFunction<? super Identifier, ? super Object, ?> remappingFunction) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.compute(key, remappingFunction);
		}
		// ==================================================
		public Object remove(Object key) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.remove(key);
		}
		public boolean remove(Object key, Object value) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.remove(key, value);
		}
		// ==================================================
		public boolean replace(Identifier key, Object oldValue, Object newValue) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.replace(key, oldValue, newValue);
		}
		public Object replace(Identifier key, Object value) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.replace(key, value);
		}
		public void replaceAll(BiFunction<? super Identifier, ? super Object, ?> function) {
			McbsEditorFileTab.this.addFilterEditCount();
			super.replaceAll(function);
		}
		// ==================================================
		public Object merge(Identifier key, Object value, BiFunction<? super Object, ? super Object, ?> remappingFunction) {
			McbsEditorFileTab.this.addFilterEditCount();
			return super.merge(key, value, remappingFunction);
		}
		// ==================================================
	}
	// ================================================== ==================================================
	//                                      ReadOnlyStats IMPLEMENTATION
	// ================================================== ==================================================
	/**
	 * {@link IStatsProvider} implementation that acts as a wrapper for another
	 * {@link IStatsProvider} instance, exposing no functions for mutability.
	 */
	private static final @ApiStatus.Internal class ReadOnlyStats implements IStatsProvider
	{
		// ==================================================
		private final @NotNull IStatsProvider stats;
		// ==================================================
		public ReadOnlyStats(@NotNull IStatsProvider stats) throws NullPointerException {
			this.stats = Objects.requireNonNull(stats);
		}
		// ==================================================
		public final @Override <T> int getIntValue(Stat<T> stat) {
			return this.stats.getIntValue(stat);
		}
		public final @Override <T> int getIntValue(@NotNull StatType<T> type, @NonNull T subject) throws NullPointerException {
			return this.stats.getIntValue(type, subject);
		}
		// ==================================================
	}
	// ================================================== ==================================================
}
