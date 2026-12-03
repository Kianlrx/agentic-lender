# Real data sources: Property Price Register (house sales) and ECB (interest rates).
# Used by train_valuation.py to train the valuation model and write data/market_context.json.

from __future__ import annotations

import csv
import io
import re
import urllib.request
import zipfile
from pathlib import Path

import pandas as pd

PPR_URL = "https://www.propertypriceregister.ie/website/npsra/ppr/npsra-ppr.nsf/Downloads/PPR-ALL.zip/$FILE/PPR-ALL.zip"
ECB_API = "https://data-api.ecb.europa.eu/service/data/"
ECB_DEPOSIT_RATE = "FM/D.U2.EUR.4F.KR.DFR.LEV"               # ECB deposit facility rate
ECB_IE_MORTGAGE_RATE = "MIR/M.IE.B.A2C.A.R.A.2250.EUR.N"     # Irish new mortgages for house purchase
VAT_RATE = 0.135                                             # new homes are listed in the PPR without VAT
APARTMENT = re.compile(r"\b(?:apartment|apt|flat|penthouse|duplex)\b", re.IGNORECASE)
TRAIN_MONTHS = 36                                            # only recent sales reflect today's prices


# downloads the whole register (about 20 MB) unless it is already there
def download_ppr(raw_dir: str | Path, refresh: bool = True) -> Path:
    path = Path(raw_dir) / "PPR-ALL.zip"
    if refresh or not path.exists():
        path.parent.mkdir(parents=True, exist_ok=True)
        with urllib.request.urlopen(PPR_URL, timeout=120) as response:
            path.write_bytes(response.read())
    return path


# "€320,000.00" -> 320000.0
def _price(text: str) -> float:
    return float(re.sub(r"[^\d.]", "", str(text)) or "nan")


# register zip -> one row per full-market-price residential sale
def load_ppr(zip_path: str | Path) -> pd.DataFrame:
    with zipfile.ZipFile(zip_path) as z:
        raw = pd.read_csv(z.open(z.namelist()[0]), encoding="cp1252", dtype=str)
    raw.columns = ["date", "address", "county", "eircode", "price", "not_full_market_price",
                   "vat_exclusive", "description", "size"]
    df = raw[raw["not_full_market_price"].str.strip().str.lower() == "no"].copy()
    df["date"] = pd.to_datetime(df["date"], dayfirst=True)
    df["price"] = df["price"].map(_price)
    df.loc[df["vat_exclusive"].str.strip().str.lower() == "yes", "price"] *= 1 + VAT_RATE
    df["new_build"] = df["description"].str.contains("New", case=False, na=False).astype(int)
    df["apartment"] = df["address"].str.contains(APARTMENT, na=False).astype(int)
    df["routing_key"] = df["eircode"].fillna("").str.replace(" ", "").str.upper().str[:3]
    df.loc[df["routing_key"].str.len() != 3, "routing_key"] = "unknown"
    return df[df["price"].between(50_000, 3_000_000)][
        ["date", "county", "routing_key", "new_build", "apartment", "price"]]


# the last TRAIN_MONTHS of sales, with each sale's age in months
def training_window(df: pd.DataFrame) -> pd.DataFrame:
    latest = df["date"].max()
    recent = df[df["date"] > latest - pd.DateOffset(months=TRAIN_MONTHS)].copy()
    recent["months_ago"] = (latest - recent["date"]).dt.days / 30.44
    return recent


# latest value of an ECB data series, e.g. ("2026-10", 3.43)
def ecb_latest(series: str) -> tuple[str, float]:
    url = f"{ECB_API}{series}?lastNObservations=1&format=csvdata"
    with urllib.request.urlopen(url, timeout=30) as response:
        row = list(csv.DictReader(io.StringIO(response.read().decode("utf-8"))))[-1]
    return row["TIME_PERIOD"], float(row["OBS_VALUE"])


# median price over the last 12 months and the change vs the 12 months before
def _trend(sales: pd.DataFrame, latest: pd.Timestamp) -> dict | None:
    last = sales[sales["date"] > latest - pd.DateOffset(months=12)]["price"]
    before = sales[(sales["date"] <= latest - pd.DateOffset(months=12))
                   & (sales["date"] > latest - pd.DateOffset(months=24))]["price"]
    if len(last) < 30 or len(before) < 30:
        return None
    change = (last.median() / before.median() - 1) * 100
    return {"annual_price_change_pct": round(change, 1), "median_price": round(last.median(), -3),
            "note": f"{len(last):,} sales in the last 12 months (Property Price Register)."}


# data/market_context.json, built from the register and ECB rates
def market_context(df: pd.DataFrame) -> dict:
    latest = df["date"].max()
    deposit_date, deposit = ecb_latest(ECB_DEPOSIT_RATE)
    mortgage_date, mortgage = ecb_latest(ECB_IE_MORTGAGE_RATE)
    national = _trend(df, latest)
    return {
        "as_of": latest.date().isoformat(),
        "source_note": "Built by train_valuation.py from the Property Price Register (sales up to "
                       f"{latest.date().isoformat()}) and ECB statistics. Prices are medians of full-market-price "
                       "sales; run python train_valuation.py to refresh.",
        "sources": "Property Price Register, ECB",
        "national": {**national, "note": national["note"].replace("sales", "sales nationally")},
        "interest_rates": {
            "ecb_deposit_rate_pct": deposit,
            "typical_new_mortgage_rate_pct": mortgage,
            "note": f"ECB deposit rate as of {deposit_date}; average Irish rate on new mortgages for house "
                    f"purchase in {mortgage_date} (ECB MFI interest rate statistics).",
        },
        "counties": {county: trend for county, sales in df.groupby("county")
                     if (trend := _trend(sales, latest))},
    }
