# AL-AI Engine

The AI part of **Agentic Lender (AL)**, an Irish mortgage / HELOC lending platform (3rd-year group project).

A standalone console app that reads one loan application (a local sample file or Firestore) and runs an
"AI committee" of four agents on it, printing every step. `watch.py` does the same automatically for every
application submitted through the web app, and saves the result, including the proposed **APR**, to Firestore.

> **AI recommendation only. Estimates, not a lending decision. Final decision is made by a human underwriter.**

---

## Setup (Windows, PowerShell)

```powershell
cd ai-engine
py -3.13 -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python train_valuation.py          # downloads the Property Price Register, trains the valuation model,
                                   # and refreshes data/market_context.json (PPR + ECB rates)
copy .env.example .env             # then fill in whatever keys you have (all optional)
```

Run the tests (the numbers the underwriter relies on):

```powershell
python -m pytest
```

### Optional: LLMs (all free)

Every provider is optional. A missing key, a stopped server or a failed call is skipped and reported in the output.

| Provider | How to set it up | Model (in `config.yaml`) |
|---|---|---|
| **Ollama** (local) | Install from <https://ollama.com>, then `ollama pull llama3`. Ollama runs in the background on `http://localhost:11434`. | `llama3` |
| **Groq** (cloud) | Sign up at <https://console.groq.com>, create a key, put it in `.env` as `GROQ_API_KEY=...` | `openai/gpt-oss-20b` (the free plan has no Llama models) |
| **Google Gemini** (cloud) | Get a key at <https://aistudio.google.com/apikey>, put it in `.env` as `GEMINI_API_KEY=...` | `gemini-3.5-flash-lite` |

Model IDs change over time. They live in `config.yaml`, not in the code (checked October 2026).
Note: Google may use free-tier Gemini prompts to improve its products. The engine only sends figures and
warnings to LLMs, never names or other personal data.

### Optional: Firestore

1. Firebase console > Project settings > Service accounts > **Generate new private key**.
2. Save the JSON **outside the repo** (or name it `*service-account*.json`, which is gitignored).
3. In `.env`, set `GOOGLE_APPLICATION_CREDENTIALS=C:\path\to\service-account.json`
   and `FIREBASE_PROJECT_ID=benchodlender`. The project ID must match the web
   app's Firebase project.
4. Web app applications (the mortgage form saved under `applicationData`) are mapped by
   `al_ai/web_form.py`. Every assumption it makes is listed in the result's `notes`, for example
   "Property type 'House' valued as semi-detached".

### Underwriter-triggered AI API

The web app's **Start AI Analysis** button calls this API. Run it in a separate
terminal from the web app, with the Firestore service-account configuration
above:

```powershell
cd ai-engine
.\.venv\Scripts\Activate.ps1
$env:WEB_APP_ORIGINS = "http://localhost:5173,http://127.0.0.1:5173"
python api.py
```

The API listens on `http://127.0.0.1:8000` by default. It verifies the caller's
Firebase ID token, checks AI consent, runs the committee, and saves the full
assessment and summary to Firestore. Configure `VITE_AI_API_URL` in the web
app's build environment when the API is hosted elsewhere. Until account roles
are implemented, any signed-in user can trigger an assessment. The API does
not make or mint lending decisions.

`watch.py` remains available as a command-line alternative for automatically
assessing submitted applications; it is not required for the button workflow.

### What the web form gives the engine

| Engine input | From the web form | Notes |
|---|---|---|
| income | applicant 1 `grossAnnualSalary` (+ overtime/bonus/commission if `Regular`) | non-EUR income is not counted |
| co-applicant income | applicant 2, same rule | |
| debts (monthly) | `loans[].repayment`, 3% of each credit card `limit`, `maintenanceAndChildcare`, existing mortgage repayments | refinanced loans and the mortgage being switched are left out |
| deposit | `purchasePrice - loanAmount`; gifts from `funds` with "gift" in the source | |
| property | `propertyType`, `floorArea`, `bedrooms`, `yearBuilt`, `ber`; county from `propertyAddress` or a Dublin Eircode | no bathrooms on the form: 1 assumed (keeps the value low) |
| consent | `consent.aiAnalysis` | no consent, no assessment |
| red flags | `insolvency`, forbearance, buy-to-let / holiday home, self-build | always sent to a human (`REFER`) |

The form does not ask whether the buyer is a **first-time buyer**, so the stricter second-time-buyer LTI
limit is used unless they clearly own a home. Adding that question to the form would fix it.
PPSN, date of birth, email, phone and address are never read.

### What the mobile app gives the engine

The Android app saves flat fields on `applications/{uid}` (mapped in `al_ai/mobile_form.py`):
`grossAnnualIncome`, card limits (3% a month), `existingLoanRepayment`, `otherMonthlyCommitments`,
`depositAmount`/`depositSource`, `loanAmount`/`loanTermYears` (or `requestedCreditLimit`/`drawPeriodYears` for a
HELOC, priced on the combined LTV with `existingFirstMortgageBalance`), `purchasePrice`/`estimatedHomeValue`,
`propertyType`, `occupancyType`, and `consent_aiAnalysis`. The first-time-buyer status comes from `loanPurpose`.

The mobile app does **not** collect BER, floor area, bedrooms or year built, so mobile applications get no
valuation (always `REFER`) and no green discount. The APR is priced on the purchase price LTV. Co-applicant
income and additional bonus income are not counted.

---

## Demo commands

```powershell
python main.py --sample samples/affordable.json     # BER A2, within limits      -> LOW risk, APPROVE
python main.py --sample samples/borderline.json     # asking price 15% over estimate -> MEDIUM risk, REFER
python main.py --sample samples/breach.json         # DTI and LTI over limits    -> HIGH risk, DECLINE
python main.py --sample samples/web_application.json  # web app document: B2 house -> APR 3.40% (green)
python main.py --sample samples/mobile_application.json  # mobile app document: no BER -> APR 3.65%, REFER

python main.py --sample samples/breach.json --no-llm     # force numbers-only mode
python main.py --sample samples/affordable.json -v       # also show inputs used + formulas (cross-check)
python main.py --sample samples/affordable.json --json   # full structured result, for the web team

python main.py --list                                     # application IDs, loan type, status
python main.py --firestore <applicationId>
python main.py --firestore <applicationId> --write-back   # shows the exact document, asks y/N first

python watch.py            # assess every new submission automatically (Ctrl+C to stop)
python watch.py --once     # assess applications that are waiting, then stop
```

`watch.py` listens to `applications` where `status == "Applied"` (what the web app sets on submit) and
assesses each one without an `aiAssessment`. Run only one watcher at a time.

The demo works with **no API keys and no Ollama** (numbers-only mode), with **only Ollama**, or with all three LLMs.

---

## How it works

```
application (sample JSON or Firestore)
        │
        ▼
 1. Affordability Agent ──► 2. Valuation Agent ──► 3. Market and Macro Researcher Agent ──► 4. Underwriting Strategist Agent
    (Python maths)            (scikit-learn model)    (static market file)                   (each LLM votes + Python rules,
                                                                                               Python combines the votes)
        │
        ▼
 summary (DTI, LTV, risk rating, recommendation) + SHA-256 assessment hash
```

**Python does all the numbers. LLMs only explain and vote.** Every figure (repayment, DTI, LTI, LTV,
disposable income, valuation difference) comes from `al_ai/calculations.py`, which is covered by pytest.
LLMs get the finished figures and are told not to recalculate them.

1. **Affordability Agent**: normalises income to yearly (weekly/monthly/yearly, plus other income and any
   co-applicant), sums monthly debts, then calculates the monthly repayment (standard amortisation),
   the repayment at a stressed rate (rate + 2 points), DTI (existing debts + new repayment over gross monthly
   income), LTI, disposable income after tax, debts, repayment and living costs, and a borrowing-capacity
   estimate (the lowest of the LTI cap, stressed-DTI cap and deposit/LTV cap). Each figure is checked against
   its threshold, e.g. `DTI 44% exceeds limit 35%`. Any defaulted assumption (rate, term, first-time-buyer
   status) is listed as a warning.
2. **Valuation Agent**: a `HistGradientBoostingRegressor` (trained on log price) is trained on the last three
   years of real sales from the [Property Price Register](https://www.propertypriceregister.ie) (full market
   price only; new homes have VAT added back). The register only records county, Eircode, date, price and
   new or second-hand, so the estimate is the **typical price for that kind of home in that Eircode area**,
   not a valuation of the specific house: size, bedrooms, BER and condition are not in the data. Hold-out
   error on the newest three months of sales is about 31%, so the overvaluation check and LTV use the top of
   the normal range (estimate + that error) rather than the middle. It needs a property type, county and
   Eircode; without them it returns `UNAVAILABLE` and pricing falls back to the purchase price.
3. **Market and Macro Researcher Agent**: reads `data/market_context.json`, built by `train_valuation.py`
   from the register (median price and 12-month change, nationally and per county) and the ECB (deposit
   facility rate, and the average Irish rate on new mortgages for house purchase). It says where the figures
   come from and their date, and warns when they are more than 90 days old.
4. **Underwriting Strategist Agent**: a fixed Python rules baseline plus every available LLM vote
   independently (`APPROVE` / `APPROVE_WITH_CONDITIONS` / `REFER` / `DECLINE`, confidence, reasons,
   conditions). LLM replies must be valid JSON. A bad reply is retried once, then recorded as `ERROR`.
   **If all votes agree, that is the recommendation. Any disagreement or tie becomes `REFER` for human
   review.** It never declines an incomplete assessment. It also works out the **proposed APR** (below).

### APR and the Green Mortgage discount

Python sets the APR from the rate card in `config.yaml` (prototype rates, no fees, so APR = interest rate):

| LTV | APR |
|---|---|
| up to 60% | 3.45% (345 bps) |
| up to 80% | 3.65% (365 bps) |
| up to 90% | 3.85% (385 bps) |
| above 90% | no APR (outside the rate card) |

BER **A1–B3** takes **25 bps** off (Green Mortgage). Example: 79% LTV, BER B2 → 365 − 25 = **340 = 3.40%**.
The LTV is the valuation LTV (loan / lower of price and estimate); without a valuation, the purchase price is
used. The APR is in basis points (`aprBasisPoints`) because the ledger stores whole numbers. It is a
**proposed** rate: the underwriter confirms it, and it is part of the hashed assessment, so it can't be
changed later without the hash changing.

Every agent returns the same structure (`al_ai/models.py` → `AgentOutput`), ready for Firestore and the
AL-Web AI Audit Console:

```json
{ "agent": "Affordability Agent", "status": "OK | WARNING | UNAVAILABLE | ERROR",
  "result": {...}, "confidence": 0.0, "inputs_used": {...}, "warnings": ["..."],
  "reasoning": "LLM text, or 'numbers-only mode'", "model": "groq/openai/gpt-oss-20b | python-only",
  "timestamp": "ISO 8601 UTC" }
```

`inputs_used` and `result.formulas` show which raw application values each figure came from, so the
underwriter can cross-check every AI figure. `assessment_hash` is a SHA-256 of the assessment (without the
borrower's name), so the ledger can detect later changes.

### Guard rails
- No final decisions: every output carries the human-underwriter disclaimer.
- Thresholds come from `config.yaml` (prototype defaults; check against current Central Bank of Ireland
  mortgage measures). If a Firestore risk settings document exists, its values override the defaults.
- If the borrower has not consented to AI-assisted analysis (`ai_consent: false`), the engine refuses to run.
- Only figures go to LLMs. No personal data beyond the first name is shown, and none is logged.
- Secrets live in `.env` (gitignored), never in code.

## Integration boundary

Firestore access uses the Admin SDK service account, not the signed-in browser/mobile user's permissions.
The engine reads `applications/{applicationId}` and optional `settings/riskThresholds`. When it saves
(`watch.py`, or `--write-back` after y/N), it writes in one batch:

- `applications/{applicationId}/aiAssessments/{assessmentId}`: the full result (every agent, every vote)
- `applications/{applicationId}.aiAssessment`: a short summary for the web app and the ledger:

```json
{ "status": "assessed", "assessmentId": "...", "assessment_hash": "64 hex chars",
  "aprBasisPoints": 340, "greenDiscountBps": 25, "greenDiscountApplied": true, "greenMortgageEligible": true,
  "recommendation": "APPROVE_WITH_CONDITIONS", "underwriterOption": "Conditionally Approve",
  "riskRating": "LOW", "dti": 0.25, "lti": 2.84, "ltv": 0.79, "disclaimer": "...", "assessedAt": "..." }
```

`aprBasisPoints` and `assessment_hash` are the names `ledger/scripts/mintDemo.js` reads.
`greenDiscountApplied` is true only when the 0.25% Green Mortgage discount (BER A1-B3) is in the APR;
`greenMortgageEligible` can be true while no discount is applied (for example LTV above the rate card). Applications
without consent get `{"status": "not_assessed"}` and failures get `{"status": "error"}`, so they are not
retried forever. The engine never changes `status`: approving is the underwriter's job.

### Testing with the Firestore emulator

The end-to-end tests run against the official local emulator (needs Java), so no real data is touched:

```powershell
# terminal 1, repo root
npx firebase-tools emulators:start --only firestore --project demo-agentic-lender
# terminal 2, ai-engine
$env:FIRESTORE_EMULATOR_HOST = "127.0.0.1:8080"
$env:GOOGLE_CLOUD_PROJECT = "demo-agentic-lender"
python -m pytest
```

Without `FIRESTORE_EMULATOR_HOST` those tests are skipped.

### Project layout

```
main.py                 CLI (argparse)
watch.py                assesses new Firestore submissions automatically
train_valuation.py      downloads the PPR, trains the model, refreshes market data
config.yaml             thresholds, assumptions, model IDs
al_ai/calculations.py   pure maths (tested)
al_ai/models.py         Application, AgentOutput, CommitteeResult (Pydantic)
al_ai/agents/           the four agents
al_ai/committee.py      runs the agents in order; no I/O, so an API can reuse it
al_ai/llm_clients.py    Ollama / Groq / Gemini wrappers, JSON validation + retry
al_ai/valuation_model.py  scikit-learn pipeline (county, Eircode area, new build, apartment)
al_ai/real_data.py     Property Price Register and ECB downloads, market context
al_ai/firestore_adapter.py  all Firestore access, saving assessments
al_ai/web_form.py       web app mortgage form -> Application
al_ai/mobile_form.py    mobile app application -> Application
al_ai/display.py        rich console output
```

---

## Next steps

- **FastAPI endpoint** (next sprint): `POST /assess` would build an `Application` from the request body and
  return `run_committee(app, load_config(), LLMRouter.from_config(cfg)).model_dump()`. `committee.py` does no
  printing or file I/O, so no changes are needed there.
- **Porting to CrewAI**: each agent already has a `role`, a `goal` and a `run()` step, so it maps one to one:
  `role`/`goal` become a CrewAI `Agent`, and `run()` becomes a `Task` whose tool is the existing Python
  function (the calculations stay as tools, not LLM work). The four tasks run in a sequential `Crew`,
  matching `committee.py`. The vote combining in `strategist.combine()` stays in plain Python. This demo keeps
  a plain loop so every step is easy to explain and debug.
- Add size and bedrooms to the valuation (the register has neither; a listings dataset would be needed).
- Refresh the market data on a schedule instead of by hand.
