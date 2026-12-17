# Data

| File | What it is |
|---|---|
| `market_context.json` | Real market and rate context, built by `python train_valuation.py`: median prices and 12-month change from the [Property Price Register](https://www.propertypriceregister.ie) (nationally and per county), the ECB deposit facility rate, and the average Irish rate on new mortgages for house purchase (ECB MFI interest rate statistics). `as_of` is the date of the newest sale in the register. |
| `raw/` | The downloaded register (`PPR-ALL.zip`, about 20 MB). Not committed; `train_valuation.py` downloads it. |

The valuation model (`models/valuation.joblib`) is trained on the last three years of full-market-price
sales in the register. Run `python train_valuation.py` to retrain and refresh `market_context.json`
(`--cached` reuses an already downloaded register).
