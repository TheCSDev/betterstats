package com.thecsdev.betterstats.client.gui.panel;

import com.thecsdev.betterstats.BetterStats;
import com.thecsdev.betterstats.api.mcbs.controller.tab.McbsEditorFileTab;
import com.thecsdev.betterstats.api.mcbs.controller.tab.McbsEditorHomepageTab;
import com.thecsdev.betterstats.api.mcbs.controller.tab.McbsEditorSettingsTab;
import com.thecsdev.betterstats.api.mcbs.view.McbsEditorGUI;
import com.thecsdev.betterstats.api.mcbs.view.statsview.StatsViewUtils;
import com.thecsdev.betterstats.api.mcbs.view.tab.McbsEditorHomepageTabGUI;
import com.thecsdev.betterstats.mcbs.view.menubar.MenubarItemFile;
import com.thecsdev.betterstats.mcbs.view.statsview.StatsViewGeneral;
import com.thecsdev.betterstats.resource.BLanguage;
import com.thecsdev.betterstats.resource.BSprites;
import com.thecsdev.betterstats.resource.BTextures;
import com.thecsdev.common.util.enumerations.CompassDirection;
import com.thecsdev.commonmc.api.client.gui.TElement;
import com.thecsdev.commonmc.api.client.gui.ctxmenu.TContextMenu;
import com.thecsdev.commonmc.api.client.gui.label.TLabelElement;
import com.thecsdev.commonmc.api.client.gui.misc.TFillColorElement;
import com.thecsdev.commonmc.api.client.gui.misc.TTextureElement;
import com.thecsdev.commonmc.api.client.gui.panel.TPanelElement;
import com.thecsdev.commonmc.api.client.gui.tooltip.TTooltip;
import com.thecsdev.commonmc.api.client.gui.widget.TButtonWidget;
import com.thecsdev.commonmc.api.client.gui.widget.TClickableWidget;
import com.thecsdev.commonmc.api.client.gui.widget.stats.TTextualStatWidget;
import com.thecsdev.commonmc.api.stats.util.*;
import com.thecsdev.commonmc.api.util.modinfo.ModInfoProvider;
import com.thecsdev.commonmc.resource.TComponent;
import com.thecsdev.commonmc.resource.TLanguage;
import com.thecsdev.commonmc.resource.TSprites;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.Future;
import java.util.function.Consumer;

import static com.thecsdev.betterstats.BetterStats.MOD_ID;
import static com.thecsdev.betterstats.api.mcbs.view.statsview.StatsViewUtils.GAP;
import static com.thecsdev.betterstats.client.BetterStatsClient.getLastLoginTime;
import static com.thecsdev.betterstats.mcbs.view.menubar.MenubarItemAbout.showUriScreen;
import static com.thecsdev.commonmc.resource.TComponent.gui;
import static java.lang.System.currentTimeMillis;
import static net.minecraft.network.chat.Component.literal;
import static net.minecraft.network.chat.Component.translatable;

/**
 * {@link TPanelElement} whose interface serves as the local-player's personal
 * space, featuring statistics and utilities related to them.
 * <p>
 * Primarily found in {@link McbsEditorHomepageTabGUI}s.
 */
@ApiStatus.Internal
@Environment(EnvType.CLIENT)
public final class PersonalHomePanel extends TPanelElement.Paintable
{
	// ================================================== ==================================================
	//                                  PersonalHomePanel IMPLEMENTATION
	// ================================================== ==================================================
	private final @NotNull McbsEditorHomepageTab tab;
	// ==================================================
	public PersonalHomePanel(@NotNull McbsEditorHomepageTab tab) {
		this.tab = Objects.requireNonNull(tab);
		outlineColorProperty().set(0xFF000000, PersonalHomePanel.class);
		scrollPaddingProperty().set(10, PersonalHomePanel.class);
	}
	// ==================================================
	protected final @Override void initCallback() {
		initModSummary();
		initQuickAccess();
		initFeaturedStats();
		initNewsAsync();
	}
	// --------------------------------------------------
	/**
	 * Initializes the "mod summary" section of the panel, which provides a brief overview
	 * of the mod, including its name, version, and links to relevant resources.
	 */
	private final void initModSummary() {
		final var modSummary = new ModSummaryPanel();
		modSummary.setBounds(computeNextYBounds(40, 0));
		add(modSummary);
	}
	// --------------------------------------------------
	/**
	 * Initializes the "quick access" section of the panel, which provides shortcuts to
	 * commonly used features and utilities.
	 */
	private final void initQuickAccess()
	{
		//group label
		StatsViewUtils.initGroupLabel(this, TLanguage.gui_fileChooser_quickAccess());

		//main panel
		final var quickAccess = new QuickAccessPanel();
		quickAccess.setBounds(computeNextYBounds(40, GAP));
		add(quickAccess);
		/* - Not needed yet
		final var ebb = quickAccess.getBounds();

		//hover-scroll elements for the entries panel
		final var scroll_left = new THoverScrollElement.Panel(quickAccess);
		scroll_left.directionProperty().set(CompassDirection.WEST, PersonalHomePanel.class);
		scroll_left.setBounds(ebb.x, ebb.y, 15, ebb.height);
		add(scroll_left);
		final var scroll_right = new THoverScrollElement.Panel(quickAccess);
		scroll_right.directionProperty().set(CompassDirection.EAST, PersonalHomePanel.class);
		scroll_right.setBounds(ebb.endX - 15, ebb.y, 15, ebb.height);
		add(scroll_right);

		final var lbl_left = new TLabelElement(literal("<"));
		lbl_left.textAlignmentProperty().set(CompassDirection.CENTER, PersonalHomePanel.class);
		lbl_left.setBounds(scroll_left.getBounds());
		scroll_left.add(lbl_left);
		final var lbl_right = new TLabelElement(literal(">"));
		lbl_right.textAlignmentProperty().set(CompassDirection.CENTER, PersonalHomePanel.class);
		lbl_right.setBounds(scroll_right.getBounds());
		scroll_right.add(lbl_right);
		*/
	}
	// --------------------------------------------------
	/**
	 * Initializes the "featured statistics" section of the panel, which displays a selection
	 * of important statistics related to the local player, such as playtime and deaths.
	 */
	private final void initFeaturedStats()
	{
		//preparation
		final var bb        = getBounds();
		final var pad       = scrollPaddingProperty().getI();
		final var lpTab     = McbsEditorFileTab.LOCALPLAYER;
		final var lpFilters = lpTab.getStatFilters();
		final var lpStats   = lpTab.getStats();
		final var distUnit  = lpFilters.getProperty(StatsViewGeneral.DistanceUnit.class, StatsViewGeneral.DistanceUnit.FID, StatsViewGeneral.DistanceUnit.VANILLA);
		final var timeUnit  = lpFilters.getProperty(StatsViewGeneral.TimeUnit.class, StatsViewGeneral.TimeUnit.FID, StatsViewGeneral.TimeUnit.VANILLA);

		//featured general statistics
		StatsViewUtils.initGeneralStats(this, BLanguage.gui_homeTab_featuredStats(), List.of(
				new CustomStat(Stats.PLAY_TIME, lpStats),
				new CustomStat(Stats.TIME_SINCE_DEATH, lpStats),
				new CustomStat(Stats.DEATHS, lpStats)
		), widget -> {
			final var stat = widget.statProperty().get();
			assert stat != null;
			if(stat.isDistance())
				widget.formatterOverrideProperty().set(distUnit.getFormatter(), StatsViewGeneral.class);
			else if(stat.isTime())
				widget.formatterOverrideProperty().set(timeUnit.getFormatter(), StatsViewGeneral.class);
		});

		final var sessionTime = new TTextualStatWidget(
				BLanguage.stat_betterstats_timeSinceLogin(),
				literal(timeUnit.getFormatter().format(StatFormatter.TIME, (int) (currentTimeMillis() - getLastLoginTime()) / 50)));
		sessionTime.setBounds(computeNextYBounds(18, GAP));
		add(sessionTime);

		//panel for centering item, block, and mob stats
		final var ibmPanel = new TPanelElement.Transparent();
		ibmPanel.scrollPaddingProperty().set(0, PersonalHomePanel.class);
		ibmPanel.setBounds(computeNextYBounds(255, GAP));

		//featured item statistics
		StatsViewUtils.initItemStats(ibmPanel, null, getTopStats(ItemStats.getItemStats(lpStats, null, null), 7));

		//featured block statistics
		StatsViewUtils.initBlockStats(ibmPanel, null, getTopStats(BlockStats.getBlockStats(lpStats, null, null), 7));

		//featured mob statistics
		StatsViewUtils.initMobStats(ibmPanel, null, getTopStats(EntityStats.getEntityStats(lpStats, null, null), 5));

		//and finally, center that panel and add it to this panel
		ibmPanel.setBounds(ibmPanel.getContentBounds());
		ibmPanel.move((bb.width - (pad * 2) - ibmPanel.getBounds().width) / 2, 0);
		add(ibmPanel);
	}
	// --------------------------------------------------
	/**
	 * Initializes the "news" section of the panel, which displays the latest news.
	 * This section is populated asynchronously, fetching data from REST-ful APIs and
	 * updating the GUI once the data is available.
	 */
	private final void initNewsAsync()
	{
		//wait for news to be obtained
		final var client = Objects.requireNonNull(getClient(), "Missing 'client' instance");
		final var newsCf = this.tab.getNewsAsync();
		if(!newsCf.isDone()) { newsCf.thenRun(() -> client.schedule(this.tab::addEditCount)); return; }
		else if(newsCf.state() != Future.State.SUCCESS) return;

		//ensure there are any news to begin with
		final var news = newsCf.resultNow();
		if(news == null || news.isEmpty()) return;

		//group label and sections
		final var lbl_group = StatsViewUtils.initGroupLabel(this, translatable("createWorld.tab.more.title"));
		lbl_group.setBounds(lbl_group.getBounds().add(0, 5, 0, 10));
		lbl_group.textAlignmentProperty().set(CompassDirection.CENTER, PersonalHomePanel.class);
		lbl_group.textScaleProperty().set(1.1d, PersonalHomePanel.class);
		news.forEach(section -> CreditsPanel.initSection(this, section));
	}
	// ==================================================
	/**
	 * Returns a new {@link Collection} containing the "top/largest" stats from another
	 * collection of stats.
	 * @param origin The origin {@link Collection}.
	 * @param size The size of the returned {@link Collection}.
	 * @throws NullPointerException If the argument is {@code null}.
	 * @throws IllegalArgumentException If {@code size < 1}.
	 * @implNote Uses an optimized sorting algorithm that avoids wasteful sort operations.
	 */
	private static final <S extends SubjectStats<?>> @NotNull Collection<S> getTopStats(
			@NotNull Collection<S> origin, int size)
			throws NullPointerException, IllegalArgumentException
	{
		//check arguments
		Objects.requireNonNull(origin);
		if(origin.isEmpty() || size < 1) return new ArrayList<>();

		//define the priority queue that'll be used for stat ranking
		record RankedStat<S>(S stat, int weight) {}
		final var queue = new PriorityQueue<RankedStat<S>>(size, Comparator.comparingInt(RankedStat::weight));

		//iterate stats from origin with a single pass
		for(final var stat : origin)
		{
			//calculate total "weight" the current stat is worth
			int weight = 0;
			for(final int statVal : stat.getValues().values()) weight += statVal;

			//if the queue is full, check if the current item can fit in
			if(queue.size() == size) {
				//a '0' definitely will not fit in the queue
				if(weight == 0) continue;
				//compare the score against the lowest rank in the queue
				final var lowestRank = queue.peek();
				if(lowestRank != null && weight <= lowestRank.weight)
					continue; //skip current stat if it ranks below lowest rank
			}

			//add to queue
			queue.add(new RankedStat<>(stat, weight));
			if(queue.size() > size) queue.poll();
		}

		//return a sorted list containing the ranked elements
		final var stats = new ArrayList<S>(size);
		while(stats.size() < size && !queue.isEmpty())
			stats.add(queue.poll().stat);
		return stats.reversed();
	}
	// ================================================== ==================================================
	//                                    ModSummaryPanel IMPLEMENTATION
	// ================================================== ==================================================
	/**
	 * {@link TElement} implementation that displays some information about this mod.
	 */
	private static final @ApiStatus.Internal class ModSummaryPanel extends TFillColorElement
	{
		// ==================================================
		public ModSummaryPanel() { super(0x3F000000, 0x10000000); }
		// ==================================================
		protected final @Override void initCallback()
		{
			//math stuff
			final var bb       = getBounds();
			final int pad      = 5;
			final int iconSize = bb.height - (pad * 2);

			//icon
			final var icon = new TTextureElement(BTextures.icon());
			icon.setBounds(bb.x + pad, bb.y + pad, iconSize, iconSize);
			add(icon);

			//info panel
			final var info = new TElement();
			info.setBounds(
					bb.x + iconSize + (pad * 2),
					bb.y + pad,
					bb.width - iconSize - (pad * 3),
					bb.height - (pad * 2));
			initLabels(info);
			initButtons(info);
			add(info);
		}
		// ==================================================
		private final void initLabels(@NotNull TElement onto)
		{
			//prep
			assert (ModInfoProvider.getInstance() != null);
			final var bb   = onto.getBounds();
			final var info = ModInfoProvider.getInstance().getModInfo(MOD_ID);

			//labels
			final var lbl_name = new TLabelElement(BLanguage.mmName_betterstats());
			lbl_name.setBounds(0, 0, bb.width, lbl_name.fontProperty().get().lineHeight);
			lbl_name.textScaleProperty().set(0.9d, ModSummaryPanel.class);
			lbl_name.textColorProperty().set(0xFFFFFF00, ModSummaryPanel.class);
			onto.addRel(lbl_name);

			/*final var lbl_sum = new TLabelElement(BLanguage.mmSummary_betterstats());
			lbl_sum.wrapTextProperty().set(true, ModSummaryPanel.class);
			lbl_sum.textScaleProperty().set(0.75d, ModSummaryPanel.class);
			lbl_sum.setBoundsToFitText(0, lbl_name.getBounds().height + 2, bb.width);
			onto.addRel(lbl_sum);*/

			final var lbl_ver = new TLabelElement(Component.literal("v").append(info.getVersion()));
			lbl_ver.textScaleProperty().set(0.75d, ModSummaryPanel.class);
			lbl_ver.textColorProperty().set(0xFFFFFFFF, ModSummaryPanel.class);
			lbl_ver.setBoundsToFitText(bb.x, lbl_name.getBounds().endY + 4, bb.width);
			onto.add(lbl_ver);
		}
		// --------------------------------------------------
		@SuppressWarnings("removal")
		private final void initButtons(@NotNull TElement onto)
		{
			//hamburger menu button
			final var client  = Objects.requireNonNull(getClient(), "Missing 'client' instance");
			final var bb      = onto.getBounds();
			final var btn_ctx = new TButtonWidget.Paintable(COLOR_BACKGROUND, 0xFF000000, 0xFFFFFFFF);
			btn_ctx.getLabel().setText(Component.literal("☰"));
			btn_ctx.getLabel().textColorProperty().set(0xFFDDDDDD, ModSummaryPanel.class);
			btn_ctx.setBounds(bb.endX - 17, bb.endY - 17, 17, 17);
			btn_ctx.eClicked.addListener(__ -> btn_ctx.showContextMenu());
			btn_ctx.contextMenuProperty().set(__ -> new TContextMenu.Builder(client)
					.addButton(
							gui(BSprites.gui_icon_faviconCf()).append(" ").append(literal("CurseForge")),
							___ -> showUriScreen(BetterStats.getProperty("mod.link.curseforge"), true))
					.addButton(
							gui(BSprites.gui_icon_faviconMr()).append(" ").append(literal("Modrinth")),
							___ -> showUriScreen(BetterStats.getProperty("mod.link.modrinth"), true))
					.build(), ModSummaryPanel.class);
			onto.add(btn_ctx);
		}
		// ==================================================
	}
	// ================================================== ==================================================
	//                                   QuickAccessPanel IMPLEMENTATION
	// ================================================== ==================================================
	/**
	 * {@link TElement} implementation that serves as the main area for the "quick access"
	 * section of the panel.
	 * <p>
	 * This is where buttons and shortcuts to commonly used features will be placed, allowing
	 * users to quickly access important functionalities without navigating through multiple menus.
	 */
	private static final @ApiStatus.Internal class QuickAccessPanel extends TPanelElement.Paintable
	{
		// ==================================================
		public QuickAccessPanel() {
			super(0x22000000, 0, 0x33FFFFFF);
			scrollPaddingProperty().set(5, QuickAccessPanel.class);
		}
		// ==================================================
		protected void initCallback()
		{
			//use unrecommended hacky ways to obtain the mcbs-editor instance
			final var client = Objects.requireNonNull(getClient(), "Missing 'client' instance");
			final var editor = Optional.ofNullable(screenProperty().get())
					.flatMap(s -> s.findChild(c -> c instanceof McbsEditorGUI, true))
					.map(gui -> (McbsEditorGUI) gui)
					.map(McbsEditorGUI::getMcbsEditor)
					.orElse(null);

			//this shouldn't happen, but handle it just in case
			if(editor == null) {
				final int pad       = scrollPaddingProperty().getI();
				final var lbl_error = new TLabelElement(TLanguage.misc_somethingWentWrong());
				lbl_error.textAlignmentProperty().set(CompassDirection.CENTER, QuickAccessPanel.class);
				lbl_error.setBounds(getBounds().add(pad, pad, -pad * 2, -pad * 2));
				add(lbl_error);
				return;
			}

			//initialize buttons
			final var btn_myStats = initButton(
					null,
					BLanguage.gui_menubar_view_localPlayerStats(),
					__ -> editor.addTab(McbsEditorFileTab.LOCALPLAYER, true));
			btn_myStats.getLabel().setText(TComponent.head(
					Optional.ofNullable(Minecraft.getInstance().player)
							.map(p -> p.nameAndId().name())
							.orElse("Steve")
			));
			btn_myStats.getLabel().textAlignmentProperty().set(CompassDirection.CENTER, QuickAccessPanel.class);
			btn_myStats.getLabel().textScaleProperty().set(1.5d, QuickAccessPanel.class);
			initButton(
					Identifier.parse("statistics/item_used"),
					BLanguage.gui_menubar_view_vanillaScreen(),
					__ -> {
						final @Nullable var player     = client.player;
						final @Nullable var lastScreen = client.screen;
						if(player == null || lastScreen == null) return; //safety - shouldn't happen
						client.setScreen(new StatsScreen(lastScreen, player.getStats()));
					});
			initButton(
					TSprites.gui_icon_fsFolder(),
					BLanguage.gui_menubar_file_open(),
					__ -> MenubarItemFile.showOpenFileDialog(client, editor));
			initButton(
					BSprites.gui_icon_settings(),
					BLanguage.gui_menubar_file_settings(),
					__ -> editor.addTab(McbsEditorSettingsTab.INSTANCE, true));
		}
		// ==================================================
		/**
		 * Helper method to initialize a button in the quick access panel with the specified
		 * icon, tooltip, and click action.
		 * @param icon The identifier for the button's icon texture.
		 * @param tooltip The tooltip text to display when hovering over the button.
		 * @param onClick The action to perform when the button is clicked.
		 * @throws NullPointerException If a {@link NotNull} argument is {@code null}.
		 */
		private final TButtonWidget initButton(
				@Nullable Identifier icon,
				@NotNull Component tooltip,
				@NotNull Consumer<TClickableWidget> onClick) throws NullPointerException
		{
			//not null requirements
			Objects.requireNonNull(tooltip);
			Objects.requireNonNull(onClick);

			//create and add button
			final int pad = scrollPaddingProperty().getI();
			final var btn = new TButtonWidget.Flat();
			btn.setBounds(computeNextXBounds(getBounds().height - (pad * 2), GAP));
			btn.eClicked.addListener(onClick);
			btn.tooltipProperty().set(__ -> TTooltip.of(tooltip), QuickAccessPanel.class);
			add(btn);

			//create and add icon
			if(icon != null) {
				final var ico = new TTextureElement(icon);
				ico.hoverableProperty().set(false, QuickAccessPanel.class);
				ico.setBounds(btn.getBounds().add(6, 6, -12, -12));
				add(ico);
			}

			//return the button
			return btn;
		}
		// ==================================================
	}
	// ================================================== ==================================================
}
