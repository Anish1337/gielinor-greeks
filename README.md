# Gielinor Greeks

Volatility and options analytics for Grand Exchange items.

Gielinor Greeks treats GE items like stocks. Search any tradeable item and see how volatile its price is, the range it's likely to trade in over the next week or month, and the probability it ends above a target price.

![Obliterator analysis](docs/obliterator.png)

## Features

- **Item search**: find any tradeable item and see its current GE price
- **Historical volatility**: annualized volatility from the last 30 days and the last year of price history
- **Expected price range**: 90% range for the next 7 and 30 days
- **Target price probability**: enter a price and see the model's probability that the item is above it in 7 days
- **Reliability checks**: warns instead of showing misleading numbers when the data can't support them

## How it works

1. Price history comes from the [OSRS Wiki real-time prices API](https://oldschool.runescape.wiki/w/RuneScape:Real-time_Prices) (v2 timeseries). Each data point uses the midpoint of the high and low price.
2. Volatility is the annualized standard deviation of log returns, adjusted for uneven spacing between data points. The GE trades every day, so a 365-day year is used.
3. Prices are modeled as a driftless lognormal random walk (zero interest rate, since the GE pays no interest). For volatility σ, horizon T, and current price S:
   - 90% range: `S · exp(−σ²T/2 ± 1.645·σ·√T)`
   - P(price > X) = N(d₂), where `d₂ = (ln(S/X) − σ²T/2) / (σ√T)`
   The probability is the same N(d₂) term that appears in the Black-Scholes formula.

All numbers are **model estimates, not predictions**.

## Known limitations

These are places where the model's assumptions break down on GE data:

- **1 gp price steps.** For cheap items, the smallest possible move is a large percentage of the price (1 gp on a 6 gp rune is about 17%). Volatility estimates become meaningless, so the plugin shows a warning for items under 1,000 gp.
  ![Air rune warning](docs/air-rune.png)
- **Averaged prices.** The wiki reports average prices for each time interval. Averaging smooths out moves within the interval, so volatility is likely **underestimated**, especially over longer intervals.
- **Fat tails and jumps.** Game updates, new content, and drop-rate changes cause sudden price jumps that a lognormal model doesn't capture. Real ranges are wider than the model's on those days.
- **Thin trading.** Rare items trade infrequently, so a few trades can move the price and distort the estimate.
- **Historical ≠ future.** Volatility estimated from the past may not hold in the future.

## Privacy

The plugin is read-only. It sends only item IDs to the OSRS Wiki prices API, with a descriptive User-Agent, and collects no data. It does not automate anything or arrange trades between players.

## Roadmap
 
- **v1.1: Model calibration.** Backtest the 90% range against real price history and show how often outcomes actually landed inside it (e.g. "Model accuracy: 84%, target 90%").
- **v1.2: Option calculator.** Price hypothetical calls and puts on any item, with Greeks (Δ, Γ, Θ, Vega).
- **v1.3: Price chart.** Recent price history with the expected range shaded.
Suggestions and bug reports are welcome. Open an issue.

## License

BSD 2-Clause. See [LICENSE](LICENSE).
