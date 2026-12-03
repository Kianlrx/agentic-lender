# House price model (scikit-learn), trained on Property Price Register sales.
# The register only records price, address, Eircode, county, date and new/second-hand,
# so the estimate is the typical price for this kind of home in this area, not a full valuation.

from __future__ import annotations

from datetime import datetime, timezone
from pathlib import Path

import joblib
import numpy as np
import pandas as pd
import sklearn
from sklearn.compose import ColumnTransformer, TransformedTargetRegressor
from sklearn.ensemble import HistGradientBoostingRegressor
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OrdinalEncoder

CATEGORICAL = ["county", "routing_key"]
NUMERIC = ["new_build", "apartment", "months_ago"]
FEATURES = CATEGORICAL + NUMERIC
# the Eircode picks the local price area; without it there is no useful estimate
REQUIRED_PROPERTY_FIELDS = ["property_type", "county", "eircode"]


# "H91 F4C2" -> "H91"; anything else -> "unknown"
def routing_key(eircode: str | None) -> str:
    key = (eircode or "").replace(" ", "").upper()[:3]
    return key if len(key) == 3 else "unknown"


# county and Eircode area are categories, the rest are numbers
def build_pipeline() -> TransformedTargetRegressor:
    pre = ColumnTransformer([
        ("cat", OrdinalEncoder(handle_unknown="use_encoded_value", unknown_value=-1), CATEGORICAL),
        ("num", "passthrough", NUMERIC),
    ])
    model = Pipeline([("pre", pre), ("hgb", HistGradientBoostingRegressor(
        categorical_features=[0, 1], max_iter=300, learning_rate=0.08, random_state=42))])
    return TransformedTargetRegressor(regressor=model, func=np.log, inverse_func=np.exp)  # learns log(price)


def save(model, path: str | Path, metadata: dict) -> None:
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    joblib.dump({"model": model, "metadata": {**metadata, "sklearn_version": sklearn.__version__,
                                              "trained_at": datetime.now(timezone.utc).isoformat(timespec="seconds")}},
                path)


# returns {"model": ..., "metadata": ...}
def load(path: str | Path) -> dict:
    return joblib.load(path)


# application property -> model row; priced as if sold today (months_ago = 0)
def features_for(prop: dict) -> dict:
    return {"county": prop["county"], "routing_key": routing_key(prop.get("eircode")),
            "new_build": int(bool(prop.get("new_build"))),
            "apartment": int(prop.get("property_type") == "apartment"), "months_ago": 0.0}


def predict_value(bundle: dict, prop: dict) -> float:
    return float(bundle["model"].predict(pd.DataFrame([features_for(prop)])[FEATURES])[0])
