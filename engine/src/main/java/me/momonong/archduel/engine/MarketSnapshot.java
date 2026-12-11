package me.momonong.archduel.engine;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Eight UTC daily rows excerpted from Binance Vision Spot BTCUSDT, August 2024.
 * Data excerpt: CC BY-NC-SA 4.0. Prices are exactly converted to hundredths of USDT.
 * Volume and taker-buy volume are in BTC, preserving all significant digits.
 * Source archive and checksum: https://data.binance.vision/data/spot/monthly/klines/BTCUSDT/1d/
 * Dataset terms: https://github.com/binance/binance-public-data/blob/master/TERMS_AND_CONDITIONS.md
 */
final class MarketSnapshot {
    private MarketSnapshot() {}

    static final String ARCHIVE = "https://data.binance.vision/data/spot/monthly/klines/BTCUSDT/1d/BTCUSDT-1d-2024-08.zip";
    static final String SHA256 = "df41fe3260920b85da86855b4880f34618982e689081317d3d63b9b3bbcb1d53";

    static final List<MarketCase.Candle> CANDLES = Collections.unmodifiableList(Arrays.asList(
            new MarketCase.Candle("2024-08-01", 6462801, 6565978, 6230200, 6535402, 35542.26854, 16886.93292),
            new MarketCase.Candle("2024-08-02", 6535402, 6559614, 6123001, 6149833, 38820.42937, 18202.35794),
            new MarketCase.Candle("2024-08-03", 6149834, 6219822, 5985000, 6069799, 28034.71567, 12947.95791),
            new MarketCase.Candle("2024-08-04", 6069799, 6111763, 5712277, 5816100, 31616.52003, 14556.62470),
            new MarketCase.Candle("2024-08-05", 5816100, 5830559, 4900000, 5401881, 162065.59186, 77363.26323),
            new MarketCase.Candle("2024-08-06", 5401882, 5704099, 5395000, 5602201, 55884.77676, 27934.19288),
            new MarketCase.Candle("2024-08-07", 5602200, 5773605, 5455862, 5513416, 44269.37684, 21897.14983),
            new MarketCase.Candle("2024-08-08", 5513376, 6274514, 5473000, 6168599, 48349.52949, 25676.29533)));
}
