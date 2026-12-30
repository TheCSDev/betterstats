package com.thecsdev.betterstats.resource.dto;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.thecsdev.betterstats.BetterStats;
import com.thecsdev.betterstats.resource.dto.credits.CreditsSection;
import com.thecsdev.common.resource.ResourceRequest;
import com.thecsdev.common.resource.ResourceResolver;
import com.thecsdev.common.resource.protocol.HttpProtocolHandler;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

import static com.mojang.realmsclient.util.JsonUtils.getBooleanOr;
import static com.mojang.realmsclient.util.JsonUtils.getStringOr;

/**
 * This class represents TheCSDev's REST-ful APIs specifically designed for this mod.
 * The API provides various endpoints that allow the mod to fetch and interact with
 * additional features and data beyond the standard statistics screen functionality.
 */
public final @ApiStatus.Internal class BetterStatsRestAPI
{
	// ================================================== ==================================================
	//                                 BetterStatsRestAPI IMPLEMENTATION
	// ================================================== ==================================================
	private final @NotNull ZonedDateTime eol_date;
	private final @NotNull String        eol_message;
	// --------------------------------------------------
	private final @NotNull URI           endpoint_uri;
	private final @NotNull URI           credits_uri;
	private final @NotNull URI           news_uri;
	// ==================================================
	private BetterStatsRestAPI(
			@NotNull ZonedDateTime eol_date,
			@NotNull String eol_message,
			@NotNull URI endpoint_uri,
			@NotNull URI credits_uri,
			@NotNull URI news_uri) throws NullPointerException
	{
		this.eol_date     = Objects.requireNonNull(eol_date);
		this.eol_message  = Objects.requireNonNull(eol_message);
		this.endpoint_uri = Objects.requireNonNull(endpoint_uri);
		this.credits_uri  = endpoint_uri.resolve(Objects.requireNonNull(credits_uri));
		this.news_uri     = endpoint_uri.resolve(Objects.requireNonNull(news_uri));
	}
	// ==================================================
	public final @Override int hashCode() {
		return Objects.hash(this.endpoint_uri, this.credits_uri, this.news_uri);
	}
	// --------------------------------------------------
	public final @Override boolean equals(Object obj)
	{
		if(this == obj) return true;
		if(obj == null || getClass() != obj.getClass()) return false;
		final var other = (BetterStatsRestAPI) obj;
		return this.endpoint_uri.equals(other.endpoint_uri)
				&& this.credits_uri.equals(other.credits_uri)
				&& this.news_uri.equals(other.news_uri);
	}
	// ==================================================
	/**
	 * Returns the timestamp after which services are no longer available.
	 * @see #getEolMessage()
	 */
	public final @NotNull ZonedDateTime getEolDate() { return this.eol_date; }

	/**
	 * Returns the textual message that a user of said services should read
	 * after the end-of-life date is reached.
	 * @see #getEolDate()
	 */
	public final @NotNull String getEolMessage() { return this.eol_message; }
	// --------------------------------------------------
	/**
	 * Returns the {@link URI} of the RESTful API endpoint used to fetch this
	 * {@link BetterStatsRestAPI}.
	 */
	public final @NotNull URI getEndpointURI() { return this.endpoint_uri; }

	/**
	 * Returns the {@link URI} of the "Credits" endpoint in this RESTful API.
	 */
	public final @NotNull URI getCreditsURI() { return this.credits_uri; }

	/**
	 * Returns the {@link URI} of the "News" endpoint in this RESTful API.
	 */
	public final @NotNull URI getNewsURI() { return this.news_uri; }
	// ==================================================
	/**
	 * Fetches the "Credits" data from this RESTful API.
	 * @return A {@link CompletableFuture} that will complete with the fetched
	 *         {@link CreditsSection} instances.
	 */
	public final CompletableFuture<List<CreditsSection>> fetchCreditsAsync() {
		return ZonedDateTime.now().isAfter(getEolDate()) ?
				CompletableFuture.failedFuture(new IllegalStateException(getEolMessage())) :
				fetchCreditsAsync(getCreditsURI());
	}

	/**
	 * Fetches the "News" data from this RESTful API.
	 * @return A {@link CompletableFuture} that will complete with the fetched
	 *         {@link CreditsSection} {@link CreditsSection} instances.
	 */
	public final CompletableFuture<List<CreditsSection>> fetchNewsAsync() {
		return ZonedDateTime.now().isAfter(getEolDate()) ?
			CompletableFuture.failedFuture(new IllegalStateException(getEolMessage())) :
			fetchCreditsAsync(getNewsURI());
	}
	// ================================================== ==================================================
	//                                 'Static utilities' IMPLEMENTATION
	// ================================================== ==================================================
	/**
	 * The main instance of {@link BetterStatsRestAPI}.
	 */
	private static @Nullable CompletableFuture<BetterStatsRestAPI> INSTANCE;

	/**
	 * The "User-Agent" string to be used in HTTP requests.
	 */
	@SuppressWarnings("removal")
	private static final @NotNull String USER_AGENT =
			"BetterStats/" + BetterStats.getProperty("mod.version") +
			" (https://github.com/TheCSDev/betterstats; https://modrinth.com/project/n6PXGAoM; " +
			"https://curseforge.com/projects/667464) TheCSDev/1.0 (https://thecsdev.com/; " +
			"https://github.com/TheCSDev) 20260321/1.0";
	// ==================================================
	/**
	 * Fetches the REST API data from the endpoint specified in this mod's configuration.
	 * @return A {@link CompletableFuture} that will complete with the fetched
	 *         {@link BetterStatsRestAPI} instance.
	 */
	public static final CompletableFuture<BetterStatsRestAPI> fetchAsync()
	{
		//obtain the currently configured api-endpoint uri
		final var apiEndpoint = BetterStats.getConfig().getApiEndpoint();

		//if there's an existing main instance whose api-endpoint is outdated, update it
		if(INSTANCE == null || (INSTANCE.state() == Future.State.SUCCESS && !INSTANCE.resultNow().getEndpointURI().equals(apiEndpoint)))
			return (INSTANCE = fetchAsync(apiEndpoint));

		//return the main instance
		return INSTANCE;
	}

	/**
	 * Fetches the REST API data from the specified endpoint.
	 * @param apiEndpoint The endpoint {@link URI} to fetch the REST API data from.
	 * @return A {@link CompletableFuture} that will complete with the fetched
	 *         {@link BetterStatsRestAPI} instance.
	 * @throws NullPointerException If the argument is {@code null}.
	 */
	@ApiStatus.Internal
	public static final CompletableFuture<BetterStatsRestAPI> fetchAsync(
			@NotNull URI apiEndpoint) throws NullPointerException
	{
		//not null requirements
		Objects.requireNonNull(apiEndpoint);

		//determine whether TheCSDev's lifecycle data is required
		final var isTheCSDev = Optional.ofNullable(apiEndpoint.getHost()).orElse("")
				.toLowerCase(Locale.ROOT).matches("(.*\\.)?thecsdev\\.com");
		final var eolReq     = isTheCSDev ?
				TheCSLifecycle.fetchAsync().thenApply(TheCSLifecycle::parse) :
				CompletableFuture.completedFuture(new TheCSLifecycle());

		//handle requests
		return eolReq.thenCompose(lifecycle ->
		{
			//if past end-of-life, do not contact the api endpoint
			if(ZonedDateTime.now().isAfter(lifecycle.eol_date()))
				return CompletableFuture.failedFuture(new IllegalStateException(lifecycle.eol_message()));

			//construct the resource request
			final var rssReq = addRestHeaders(new ResourceRequest.Builder(apiEndpoint))
					.add(HttpProtocolHandler.HEADER_HTTP_METHOD, "GET")
					.build();

			//fetch async
			return ResourceResolver.fetchAsync(rssReq).thenApply(rssRes ->
			{
				//assert that the status code is 200
				if(rssRes.getStatus() != 200)
					throw new IllegalStateException(
							"Failed to fetch API - Status code " + rssRes.getStatus());

				//assert response content-type
				final var contentType = rssRes.getFirstOrThrow("content-type");
				if(!contentType.contains("application/json"))
					throw new IllegalStateException("Invalid 'Content-Type' response | " + contentType);

				//parse json and obtain the api object
				final var json = new Gson().fromJson(new String(rssRes.getData()), JsonObject.class)
						.getAsJsonObject("betterstats").getAsJsonObject("v5");

				//handle end-of-life
				if(getBooleanOr("eol", json, true)) {
					final var msg = getStringOr("eol_message", json, "The REST-ful API is unavailable at this time.");
					throw new UnsupportedOperationException(msg);
				}

				//return this once done
				return new BetterStatsRestAPI(
						lifecycle.eol_date(),
						lifecycle.eol_message(),
						apiEndpoint,
						Objects.requireNonNull(parseUri(json.get("credits_uri")), "Missing 'credits_uri' URI"),
						Objects.requireNonNull(parseUri(json.get("news_uri")), "Missing 'news_uri' URI"));
			});
		});
	}
	// --------------------------------------------------
	/**
	 * Fetches the built-in "Credits" data from the classpath resource.
	 * @return A {@link CompletableFuture} that will complete with the fetched
	 *         {@link CreditsSection} instances.
	 */
	public static final CompletableFuture<List<CreditsSection>> fetchBuiltInCreditsAsync() {
		return fetchCreditsAsync(URI.create("classpath:/betterstats.credits.json"));
	}

	/**
	 * Fetches the "Credits" data from the specified {@link URI}.
	 * @param creditsUri The {@link URI} to fetch the "Credits" data from.
	 * @return A {@link CompletableFuture} that will complete with the fetched
	 *         {@link CreditsSection} instances.
	 * @throws NullPointerException If the argument is {@code null}.
	 */
	public static final CompletableFuture<List<CreditsSection>> fetchCreditsAsync(@NotNull URI creditsUri)
	{
		//construct the resource request
		final var rssReq = addRestHeaders(new ResourceRequest.Builder(creditsUri))
				.add(HttpProtocolHandler.HEADER_HTTP_METHOD, "GET")
				.build();

		//fetch async
		return ResourceResolver.fetchAsync(rssReq).thenApply(rssRes ->
		{
			//assert that the status code is 200
			if(rssRes.getStatus() != 200)
				throw new IllegalStateException(
						"Failed to fetch credits - HTTP " + rssRes.getStatus());

			//assert response content-type
			final var contentType = rssRes.getFirst("content-type", "application/json");
			if(!contentType.contains("application/json"))
				throw new IllegalStateException("Invalid 'Content-Type' response | " + contentType);

			//parse json and credits
			final var json = new Gson().fromJson(new String(rssRes.getData()), JsonObject.class);
			return CreditsSection.CODEC.listOf()
					.decode(JsonOps.INSTANCE, json.get("sections"))
					.getOrThrow().getFirst();
		});
	}
	// ==================================================
	/**
	 * Adds necessary headers to the specified {@link ResourceRequest.Builder}.
	 * @param builder The builder to add headers to.
	 * @return The same builder instance, for chaining.
	 * @throws NullPointerException If the argument is {@code null}.
	 */
	@ApiStatus.Internal
	@Contract("_ -> param1")
	private static final @NotNull ResourceRequest.Builder addRestHeaders(
			@NotNull ResourceRequest.Builder builder) throws NullPointerException
	{
		//not null requirements
		Objects.requireNonNull(builder);

		//critically necessary header values
		builder.add("user-agent", USER_AGENT);

		//return the builder
		return builder;
	}
	// ==================================================
	/**
	 * Parses a {@link URI} from the specified {@link JsonElement}.
	 * @param json The JSON element to parse the {@link URI} from.
	 * @return The parsed {@link URI}, or {@code null} if the argument is {@code null}.
	 */
	@ApiStatus.Internal
	private static final @Nullable URI parseUri(@Nullable JsonElement json) {
		if(json == null || json.isJsonNull()) return null;
		try { return URI.create(json.getAsString()); } catch(Exception e) { return null; }
	}
	// ================================================== ================================================== ==================================================
	//                                     TheCSLifecycle IMPLEMENTATION
	// ================================================== ================================================== ==================================================
	/**
	 * Holds lifecycle informaiton about TheCSDev's services.
	 * @see <a href="https://thecsdev.github.io/api/lifecycle/v1/README.md">README.md</a>
	 */
	@ApiStatus.Internal
	private final record TheCSLifecycle(@NotNull ZonedDateTime eol_date, @NotNull String eol_message)
	{
		// ==================================================
		public static final URI ENDPOINT = URI.create("https://thecsdev.github.io/api/lifecycle/v1/index.json");
		// ==================================================
		public TheCSLifecycle() {
			this(ZonedDateTime.now().plusMonths(1), "Session expired. Please restart the program.");
		}
		public TheCSLifecycle {
			Objects.requireNonNull(eol_date);
			Objects.requireNonNull(eol_message);
		}
		// ==================================================
		/**
		 * Fetches lifecycle information about TheCSDev's services.<br>
		 * This information communicates whether those services reached their
		 * end-of-life.
		 */
		@ApiStatus.Internal
		public static final CompletableFuture<JsonObject> fetchAsync()
		{
			//construct the resource request
			final var rssReq = addRestHeaders(new ResourceRequest.Builder(ENDPOINT))
					.add(HttpProtocolHandler.HEADER_HTTP_METHOD, "GET")
					.build();

			//fetch async
			return ResourceResolver.fetchAsync(rssReq).thenApply(rssRes ->
			{
				//assert that the status code is 200
				if(rssRes.getStatus() != 200)
					throw new IllegalStateException(
							"Failed to fetch lifecycle data - HTTP " + rssRes.getStatus());

				//assert response content-type
				final var contentType = rssRes.getFirstOrThrow("content-type");
				if(!contentType.contains("application/json"))
					throw new IllegalStateException("Invalid 'Content-Type' response | " + contentType);

				//parse and return
				return new Gson().fromJson(new String(rssRes.getData()), JsonObject.class);
			});
		}
		// ==================================================
		/**
		 * Parses {@link TheCSLifecycle} data obtained from the {@link ENDPOINT}.
		 * @param json The input JSON data.
		 * @see #ENDPOINT
		 */
		public static final TheCSLifecycle parse(@Nullable JsonObject json)
		{
			//obtain
			final var eol_date    = (json == null) ? null : json.get("eol.date");
			final var eol_message = (json == null) ? null : json.get("eol.message");

			//validate json element types
			if(eol_date == null || !eol_date.isJsonPrimitive() || !eol_date.getAsJsonPrimitive().isString())
				throw new IllegalStateException("Missing or invalid 'eol.date' lifecycle value");
			if(eol_message == null || !eol_message.isJsonPrimitive() || !eol_message.getAsJsonPrimitive().isString())
				throw new IllegalStateException("Missing or invalid 'eol.message' lifecycle value");

			//construct
			return new TheCSLifecycle(
					ZonedDateTime.parse(eol_date.getAsString()),
					eol_message.getAsString());
		}
		// ==================================================
	}
	// ================================================== ================================================== ==================================================
}
