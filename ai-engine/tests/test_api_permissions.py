import pytest
from fastapi import HTTPException

from api import start_analysis
from al_ai import firestore_adapter


@pytest.mark.parametrize("claims", [{"uid": "applicant"}, {"uid": "broker", "role": "broker"}])
def test_analysis_requires_underwriter_before_accessing_firestore(monkeypatch, claims):
    def unexpected_database_access():
        pytest.fail("Unauthorized caller reached Firestore")

    monkeypatch.setattr(firestore_adapter, "db", unexpected_database_access)
    with pytest.raises(HTTPException) as result:
        start_analysis("application-id", claims)
    assert result.value.status_code == 403
