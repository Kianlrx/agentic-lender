from al_ai.firestore_adapter import to_application


def test_maps_current_web_application_fields():
    application = to_application(
        "web-app-id",
        {
            "borrower": "Alex Example",
            "loanRequested": "250000",
            "status": "Applied",
        },
    )

    assert application.application_id == "web-app-id"
    assert application.borrower.first_name == "Alex Example"
    assert application.loan.amount == 250000
    assert application.status == "Applied"
    assert application.ai_consent is None


def test_preserves_nested_application_field_compatibility():
    application = to_application(
        "nested-app-id",
        {
            "personalDetails": {"firstName": "Sam"},
            "loanRequest": {"amount": 300000},
        },
    )

    assert application.borrower.first_name == "Sam"
    assert application.loan.amount == 300000


def test_maps_current_android_submissions():
    application = to_application(
        "mobile-applicant",
        {
            "status": "Applied",
            "mobileData": {
                "firstName": "Alex",
                "applicationType": "Mortgage",
                "loanAmount": "250000",
                "consent_aiAnalysis": True,
            },
        },
    )
    assert application.status == "Applied"
    assert application.loan.amount == 250000
    assert application.ai_consent is True


def test_summary_saves_whether_green_discount_was_applied():
    from types import SimpleNamespace
    from al_ai.firestore_adapter import assessment_summary

    def summary(applied):
        result = SimpleNamespace(assessment_hash="ab" * 32, generated_at="2026-12-03T10:00:00+00:00",
                                 summary={"green_discount_bps": 25 if applied else 0,
                                          "green_discount_applied": applied})
        return assessment_summary(result, "id-1")

    assert summary(True)["greenDiscountApplied"] is True
    assert summary(False)["greenDiscountApplied"] is False
