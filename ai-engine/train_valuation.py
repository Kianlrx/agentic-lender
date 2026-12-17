# Trains the valuation model on real Property Price Register sales and refreshes
# data/market_context.json (PPR price trends + ECB interest rates).
# python train_valuation.py           -> downloads the latest register (about 20 MB), trains, refreshes market data
# python train_valuation.py --cached  -> reuses data/raw/PPR-ALL.zip if it is already downloaded

from __future__ import annotations

import argparse
import json

import yaml
from sklearn.metrics import mean_absolute_percentage_error, r2_score

from al_ai import real_data
from al_ai import valuation_model as vm

RAW_DIR = "data/raw"
HOLDOUT_MONTHS = 3            # test on the newest sales, trained on the older ones


def main() -> None:
    with open("config.yaml", encoding="utf-8") as f:
        cfg = yaml.safe_load(f)

    parser = argparse.ArgumentParser(description="Train the valuation model on Property Price Register sales.")
    parser.add_argument("--cached", action="store_true", help="reuse the downloaded register if present")
    args = parser.parse_args()

    zip_path = real_data.download_ppr(RAW_DIR, refresh=not args.cached)
    sales = real_data.load_ppr(zip_path)
    data = real_data.training_window(sales)
    print(f"Property Price Register: {len(sales):,} sales, training on {len(data):,} "
          f"from {data['date'].min().date()} to {data['date'].max().date()}")

    # hold out the newest months, like predicting tomorrow's sales from today's data
    test = data["months_ago"] < HOLDOUT_MONTHS
    model = vm.build_pipeline().fit(data.loc[~test, vm.FEATURES], data.loc[~test, "price"])
    pred = model.predict(data.loc[test, vm.FEATURES])
    metrics = {"r2": round(r2_score(data.loc[test, "price"], pred), 3),
               "mape": round(mean_absolute_percentage_error(data.loc[test, "price"], pred), 3),
               "test_rows": int(test.sum())}
    print(f"Hold-out (last {HOLDOUT_MONTHS} months): R2 = {metrics['r2']}, mean abs % error = {metrics['mape']:.1%}")

    vm.save(vm.build_pipeline().fit(data[vm.FEATURES], data["price"]), cfg["valuation"]["model_path"],
            {"dataset": f"Property Price Register, sales {data['date'].min().date()} to {data['date'].max().date()}",
             "synthetic": False, "rows": len(data),
             "counties": sorted(data["county"].unique()),
             "property_types": ["apartment", "detached", "semi-detached", "terraced"],
             "algorithm": "HistGradientBoostingRegressor (log price)", "holdout_metrics": metrics})
    print(f"Saved model to {cfg['valuation']['model_path']}")

    context = real_data.market_context(sales)
    with open(cfg["market"]["context_path"], "w", encoding="utf-8") as f:
        json.dump(context, f, indent=1, ensure_ascii=False)
        f.write("\n")
    rates = context["interest_rates"]
    print(f"Wrote {cfg['market']['context_path']}: {len(context['counties'])} counties, "
          f"ECB deposit {rates['ecb_deposit_rate_pct']}%, Irish new mortgages {rates['typical_new_mortgage_rate_pct']}%")


if __name__ == "__main__":
    main()
