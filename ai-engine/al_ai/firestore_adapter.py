# Reads applications from Firestore and saves assessments back.
# Web form documents (with applicationData) are mapped in web_form.py, mobile app documents in mobile_form.py;
# older shapes use FIELD_MAP below.
#
# Firestore schema:
# - applications are in the "applications" collection (config.yaml), doc ID = application ID
# - the web app writes flat borrower/loanRequested fields plus the whole form in applicationData
# - the remaining underwriting fields use the nested schema described below
# - "property.berRating" means {"property": {"berRating": ...}}
# - debts are a list of {type, monthlyRepayment}
# - threshold percents may be stored as 35 or 0.35
# Review these mappings when the application form schema changes.

from __future__ import annotations

import json
import os
from typing import Any

from pydantic import ValidationError

from al_ai.models import DISCLAIMER, Application, CommitteeResult
from al_ai.mobile_form import from_mobile, is_mobile
from al_ai.web_form import from_web_form

# our field -> Firestore field. EDIT THE RIGHT-HAND SIDE.
FIELD_MAP: dict[str, str] = {
    "loan_type": "loanType",
    "status": "status",
    "ai_consent": "consent.aiAnalysis",
    "borrower.first_name": "borrower",
    "borrower.household_status": "personalDetails.householdStatus",
    "borrower.dependants": "personalDetails.dependants",
    "borrower.first_time_buyer": "personalDetails.firstTimeBuyer",
    "borrower.joint_application": "personalDetails.jointApplication",
    "income.employment_type": "employment.employmentType",
    "income.amount": "employment.incomeAmount",
    "income.frequency": "employment.incomeFrequency",
    "income.yearly": "employment.incomeYearly",
    "income.other_income": "employment.otherIncome",
    "income.other_income_frequency": "employment.otherIncomeFrequency",
    "income.co_applicant_yearly": "coApplicant.incomeYearly",
    "debts": "debts",
    "no_existing_debts": "noExistingDebts",
    "deposit.amount": "deposit.amount",
    "deposit.gifted_amount": "deposit.giftedAmount",
    "deposit.gift_source": "deposit.giftSource",
    "deposit.savings": "deposit.savings",
    "loan.amount": "loanRequested",
    "loan.term_years": "loanRequest.termYears",
    "loan.interest_rate_pct": "loanRequest.interestRate",
    "loan.rate_type": "loanRequest.rateType",
    "loan.repayment_type": "loanRequest.repaymentType",
    "property.property_type": "property.propertyType",
    "property.floor_area_m2": "property.floorArea",
    "property.bedrooms": "property.bedrooms",
    "property.bathrooms": "property.bathrooms",
    "property.year_built": "property.yearBuilt",
    "property.ber_rating": "property.berRating",
    "property.county": "property.county",
    "property.area": "property.area",
    "property.asking_price": "property.askingPrice",
}
FULL_NAME_FALLBACK = "personalDetails.fullName"   # used if there's no first name field
DEBT_FIELDS = {"type": "type", "monthly_repayment": "monthlyRepayment"}  # inside each debt
# shown by --list: mobile app, then web app
LIST_FIELDS = {"loan_type": ["applicationType", "applicationData.applicationType"], "status": ["status"]}
# admin risk settings doc -> config.yaml threshold names
THRESHOLD_MAP = {
    "max_lti_first_time_buyer": "maxLtiFirstTimeBuyer",
    "max_lti_second_time_buyer": "maxLtiSecondTimeBuyer",
    "max_ltv": "maxLtv",
    "max_dti": "maxDti",
    "overvaluation_limit": "overvaluationLimit",
    "stress_buffer_pct_points": "stressBuffer",
}
PERCENT_THRESHOLDS = {"max_ltv", "max_dti", "overvaluation_limit"}

_db = None


# setup problem: exits with a message instead of a traceback
class FirestoreError(SystemExit):
    pass


# connects once; firebase reads GOOGLE_APPLICATION_CREDENTIALS itself
def db():
    global _db
    if _db is None and os.getenv("FIRESTORE_EMULATOR_HOST"):
        from google.cloud import firestore   # local emulator: the client needs no credentials
        _db = firestore.Client()
    if _db is None:
        path = os.getenv("GOOGLE_APPLICATION_CREDENTIALS")
        if not path or not os.path.exists(path):
            raise FirestoreError("Firestore not configured: set GOOGLE_APPLICATION_CREDENTIALS in .env to the "
                                 "path of the Firebase service account JSON (see README).")
        import firebase_admin
        from firebase_admin import firestore
        try:
            firebase_admin.get_app()
        except ValueError:
            firebase_admin.initialize_app()
        _db = firestore.client()
    return _db


# reads "a.b.c" from nested dicts, None if missing
def get_path(doc: dict, dotted: str) -> Any:
    cur: Any = doc
    for part in dotted.split("."):
        if not isinstance(cur, dict) or part not in cur:
            return None
        cur = cur[part]
    return cur


def _set_path(target: dict, dotted: str, value: Any) -> None:
    parts = dotted.split(".")
    for part in parts[:-1]:
        target = target.setdefault(part, {})
    target[parts[-1]] = value


# Firestore doc -> Application; missing or bad fields are listed, never crash
def to_application(app_id: str, doc: dict, card_pct: float = 0.03) -> Application:
    if isinstance(doc.get("applicationData"), dict):
        return from_web_form(app_id, doc, card_pct)
    if isinstance(doc.get("mobileData"), dict):
        return from_mobile(app_id, {**doc["mobileData"], "status": doc.get("status")}, card_pct)
    if is_mobile(doc):
        return from_mobile(app_id, doc, card_pct)
    data: dict = {"application_id": app_id}
    missing: list[str] = []
    for internal, remote in FIELD_MAP.items():
        value = get_path(doc, remote)
        if internal == "borrower.first_name" and not isinstance(value, str):
            value = get_path(doc, "personalDetails.firstName")
        if internal == "loan.amount" and value is None:
            value = get_path(doc, "loanRequest.amount")
        if internal == "borrower.first_name" and not value:
            full = get_path(doc, FULL_NAME_FALLBACK)
            value = str(full).split()[0] if full else None
        if internal == "debts" and isinstance(value, list):
            value = [{k: item.get(v) for k, v in DEBT_FIELDS.items() if item.get(v) is not None}
                     for item in value if isinstance(item, dict)]
        if value is None:
            missing.append(f"{internal} (Firestore: {remote})")
        else:
            _set_path(data, internal, value)

    # drop values that can't be converted (e.g. "abc" for a number)
    for _ in range(len(FIELD_MAP)):
        try:
            app = Application(**data)
            break
        except ValidationError as exc:
            for err in exc.errors():
                loc = [str(p) for p in err["loc"] if not isinstance(p, int)]
                node = data
                for part in loc[:-1]:
                    node = node.get(part, {})
                node.pop(loc[-1], None)
                missing.append(f"{'.'.join(loc)} (invalid value)")
    else:
        app = Application(application_id=app_id)
    app.missing_fields = missing
    return app


def get_application(app_id: str, cfg: dict) -> Application:
    coll = cfg["firestore"]["applications_collection"]
    snap = db().collection(coll).document(app_id).get()
    if not snap.exists:
        raise FirestoreError(f"No application '{app_id}' in collection '{coll}'. Try: python main.py --list")
    return to_application(app_id, snap.to_dict() or {}, cfg["pricing"]["credit_card_pct_of_limit"])


# prints ID, loan type and status only (no personal data)
def print_applications() -> None:
    from rich.console import Console
    from rich.table import Table

    from al_ai.config import load_config
    coll = load_config()["firestore"]["applications_collection"]
    table = Table(title=f"Applications in '{coll}'")
    for col in ("Application ID", "Loan type", "Status"):
        table.add_column(col)
    for snap in db().collection(coll).limit(100).stream():
        doc = snap.to_dict() or {}
        first = lambda paths: next((get_path(doc, p) for p in paths if get_path(doc, p)), "—")
        table.add_row(snap.id, str(first(LIST_FIELDS["loan_type"])), str(first(LIST_FIELDS["status"])))
    Console().print(table)


# reads the admin's risk thresholds (SCRUM-60), if the doc exists
def load_threshold_overrides(cfg: dict) -> dict | None:
    path = cfg["firestore"].get("settings_document")
    if not path:
        return None
    snap = db().document(path).get()
    if not snap.exists:
        return None
    doc = snap.to_dict() or {}
    out = {}
    for key, remote in THRESHOLD_MAP.items():
        value = get_path(doc, remote)
        if isinstance(value, (int, float)):
            out[key] = value / 100 if key in PERCENT_THRESHOLDS and value > 1 else value  # 35 -> 0.35
    return out


# short version on the application itself, read by the web app and the ledger
def assessment_summary(result: CommitteeResult, assessment_id: str) -> dict:
    s = result.summary
    return {"status": "assessed", "assessmentId": assessment_id,
            "assessment_hash": result.assessment_hash,          # ledger audit hash
            "aprBasisPoints": s.get("apr_basis_points"),        # ledger APR, 375 = 3.75%
            "greenDiscountBps": s.get("green_discount_bps"),
            "greenDiscountApplied": bool(s.get("green_discount_applied")),  # true when the APR includes it
            "greenMortgageEligible": s.get("green_mortgage_eligible"),
            "recommendation": s.get("recommendation"), "underwriterOption": s.get("underwriter_option"),
            "riskRating": s.get("risk_rating"), "dti": s.get("dti"), "lti": s.get("lti"), "ltv": s.get("ltv"),
            "disclaimer": DISCLAIMER, "generatedAt": result.generated_at}


# full result in the subcollection + summary on the application, in one batch
def save_assessment(app_id: str, result: CommitteeResult, cfg: dict) -> str:
    from google.cloud import firestore
    app_ref = db().collection(cfg["firestore"]["applications_collection"]).document(app_id)
    assessment_id = result.generated_at.replace(":", "-")
    batch = db().batch()
    batch.set(app_ref.collection(cfg["firestore"]["assessments_subcollection"]).document(assessment_id),
              result.model_dump())
    batch.update(app_ref, {"aiAssessment": assessment_summary(result, assessment_id)
                           | {"assessedAt": firestore.SERVER_TIMESTAMP}})
    batch.commit()
    return assessment_id


# marks an application that couldn't be assessed, so it isn't retried forever
def save_status(app_id: str, status: str, reason: str, cfg: dict) -> None:
    from google.cloud import firestore
    db().collection(cfg["firestore"]["applications_collection"]).document(app_id).update(
        {"aiAssessment": {"status": status, "reason": reason, "disclaimer": DISCLAIMER,
                          "assessedAt": firestore.SERVER_TIMESTAMP}})


# shows exactly what will be saved, asks y/N, then saves it
def write_back(app_id: str, result: CommitteeResult, cfg: dict) -> bool:
    payload = result.model_dump()
    print(f"\nAbout to write to Firestore: {cfg['firestore']['applications_collection']}/{app_id}\n")
    print(json.dumps({"aiAssessment": assessment_summary(result, "<generated_at>"),
                      cfg["firestore"]["assessments_subcollection"]: payload}, indent=2, ensure_ascii=False))
    if input("\nWrite this to Firestore? [y/N] ").strip().lower() != "y":
        print("Not written.")
        return False
    print(f"Written: assessment {save_assessment(app_id, result, cfg)}")
    return True
