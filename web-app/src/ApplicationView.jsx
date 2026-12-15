import React, { useEffect, useState } from 'react';
import { doc, onSnapshot, serverTimestamp, updateDoc } from 'firebase/firestore';
import { getBlob, getStorage, ref } from 'firebase/storage';
import { db, localRoles, findTestBroker } from './firebase';
import './ApplicationView.css';

const aiApiUrl = (import.meta.env.VITE_AI_API_URL || 'http://127.0.0.1:8000').replace(/\/$/, '');

export const getApplicationStatusClassName = (status) => {
  const normalizedStatus = String(status || 'Applied').trim().toLowerCase();
  if (['in review', 'under review', 'in_review'].includes(normalizedStatus)) return 'is-review';
  if (['applied', 'pending'].includes(normalizedStatus)) return 'is-applied';
  if (normalizedStatus === 'approved') return 'is-approved';
  if (normalizedStatus === 'denied' || normalizedStatus === 'declined') return 'is-declined';
  return '';
};

const agentHighlights = {
  'Affordability Agent': [
    ['Gross annual income', 'gross_yearly_income'],
    ['Monthly repayment', 'monthly_repayment'],
    ['Stressed repayment', 'monthly_repayment_stressed'],
    ['DTI', 'dti'],
    ['LTI', 'lti'],
    ['Monthly disposable income', 'disposable_income_monthly'],
    ['Estimated borrowing capacity', 'borrowing_capacity_estimate']
  ],
  'Valuation Agent': [
    ['Estimated property value', 'estimated_value'],
    ['Asking price', 'asking_price'],
    ['Valuation difference', 'valuation_difference_pct'],
    ['LTV', 'ltv'],
    ['Overvaluation warning', 'overvaluation_warning']
  ],
  'Market and Macro Researcher Agent': [],
  'Underwriting Strategist Agent': [
    ['Committee recommendation', 'consensus.recommendation'],
    ['Committee confidence', 'consensus.confidence'],
    ['Proposed APR', 'pricing.apr_pct']
  ]
};

const getValue = (value, path) => path.split('.').reduce(
  (current, key) => current && current[key],
  value
);

const labelFor = (key) => key
  .replace(/([a-z0-9])([A-Z])/g, '$1 $2')
  .replace(/[_-]+/g, ' ')
  .replace(/\b\w/g, character => character.toUpperCase());

// APPROVE_WITH_CONDITIONS -> Approve with conditions
const humanize = (value) => typeof value === 'string' && /^[A-Z0-9_]+$/.test(value)
  ? value.charAt(0) + value.slice(1).toLowerCase().replace(/_/g, ' ')
  : value;

const formatValue = (key, value) => {
  if (value === null || value === undefined || value === '') return 'Not provided';
  if (typeof value === 'boolean') return value ? 'Yes' : 'No';
  if (typeof value === 'number') {
    if (key === 'apr_pct') return `${value.toFixed(2)}%`;
    if (key === 'dti' || key === 'ltv' || key.endsWith('_pct')) return `${(value * 100).toFixed(1)}%`;
    if (key === 'confidence') return `${(value * 100).toFixed(0)}%`;
    if (key === 'lti') return `${value.toFixed(2)}x`;
    if (key.endsWith('_bps')) return `${value} bps`;
    if (/income|repayment|capacity|price|value|amount|deposit|requested/i.test(key)) {
      return new Intl.NumberFormat('en-IE', {
        style: 'currency',
        currency: 'EUR',
        maximumFractionDigits: 0
      }).format(value);
    }
  }
  return String(humanize(value));
};

function hasSubmittedValue(value) {
  if (value && typeof value === 'object') return Object.values(value).some(hasSubmittedValue);
  return value != null && value !== '';
}

function renderSubmittedData(value, field = '') {
  if (Array.isArray(value)) {
    return hasSubmittedValue(value) ? (
      <ul className="submitted-data-array">
        {value.map((item, index) => <li key={index}>{renderSubmittedData(item)}</li>)}
      </ul>
    ) : <span>None provided</span>;
  }

  if (value && typeof value === 'object') {
    const entries = Object.entries(value).filter(([, entry]) => entry !== null && entry !== '');
    if (!entries.length) return <span>None provided</span>;
    return (
      <dl className="submitted-data-list">
        {entries.map(([key, entry]) => (
          <div key={key} className={typeof entry === "object" && hasSubmittedValue(entry) ? "record-group" : undefined}>
            <dt>{labelFor(key)}</dt>
            <dd>{renderSubmittedData(entry, key)}</dd>
          </div>
        ))}
      </dl>
    );
  }

  if (['purchasePrice', 'loanAmount', 'grossAnnualSalary', 'netMonthlyPay', 'stampDuty', 'legalCosts', 'renovationCosts', 'balance', 'amount'].includes(field)
    && Number.isFinite(Number(value))) {
    return formatValue('amount', Number(value));
  }
  if (typeof value === 'boolean') return value ? 'Yes' : 'No';
  return String(value);
}

function SubmittedSections({ data }) {
  const { applicants, ...details } = data;
  if (!Array.isArray(applicants) || !applicants.length || applicants.some(a => !a || typeof a !== 'object')) {
    return renderSubmittedData(data);
  }
  return <>
    {applicants.map((person, i) => {
      const groups = { 'Work and income': {}, 'Assets and commitments': {}, 'Personal details': {} };
      for (const [key, value] of Object.entries(person)) {
        const group = /^(bankAccounts|otherAssets|loans|creditCards|maintenanceAndChildcare|monthlyRent)$/.test(key)
          ? 'Assets and commitments'
          : /employ|occupation|contract|salary|pay|income|currency|overtime|bonus|commission|business|ownership|profit|accountant/i.test(key)
            ? 'Work and income' : 'Personal details';
        groups[group][key] = value;
      }
      return <React.Fragment key={i}>
        {applicants.length > 1 && <h3>Applicant {i + 1} · {person.legalName}</h3>}
        {Object.entries(groups).map(([title, fields]) => (
          <details className="case-section" key={title} open={title !== 'Personal details'}>
            <summary>{title}</summary>
            {renderSubmittedData(fields)}
          </details>
        ))}
      </React.Fragment>;
    })}
    <details className="case-section">
      <summary>Property, loan, funding and declarations</summary>
      {renderSubmittedData(details)}
    </details>
  </>;
}

function AgentCard({ agent }) {
  const highlights = agentHighlights[agent.agent] || [];
  const strategist = agent.agent === 'Underwriting Strategist Agent';
  const votes = strategist ? agent.result?.votes || [] : [];

  return (
    <article className="agent-result-card">
      <div className="agent-result-heading">
        <h3>{agent.agent}</h3>
        <span className={`agent-status status-${String(agent.status || '').toLowerCase()}`}>{humanize(agent.status)}</span>
      </div>
      {/* the market agent's reasoning repeats its bullets, so show the list only */}
      {agent.agent === 'Market and Macro Researcher Agent' && agent.result?.bullets?.length ? null : (
        <p className="agent-reasoning">{agent.reasoning || 'No written summary was provided.'}</p>
      )}

      {agent.agent === 'Market and Macro Researcher Agent' && agent.result?.bullets?.length ? (
        <ul className="agent-bullet-list">
          {agent.result.bullets.map((bullet, index) => <li key={index}>{bullet}</li>)}
        </ul>
      ) : null}

      {highlights.some(([, path]) => getValue(agent.result, path) !== undefined) ? (
        <dl className="agent-highlights">
          {highlights.map(([label, path]) => {
            const value = getValue(agent.result, path);
            return value === undefined ? null : (
              <div key={path}>
                <dt>{label}</dt>
                <dd>{formatValue(path.split('.').pop(), value)}</dd>
              </div>
            );
          })}
        </dl>
      ) : null}

      {strategist && votes.length ? (
        <details className="agent-votes">
          <summary>View committee votes ({votes.length})</summary>
          {votes.map((vote, index) => (
            <div className="agent-vote" key={`${vote.model}-${index}`}>
              <strong>{vote.model}</strong>
              <span>{humanize(vote.recommendation || vote.status)}</span>
              {vote.key_reasons?.length ? <p>{vote.key_reasons.join(' · ')}</p> : null}
              {vote.conditions?.length ? <p>Conditions: {vote.conditions.join(' · ')}</p> : null}
            </div>
          ))}
        </details>
      ) : null}

      <details className="agent-technical-details">
        <summary>Inputs and calculation details</summary>
        <pre>{JSON.stringify({ inputs_used: agent.inputs_used, result: agent.result }, null, 2)}</pre>
      </details>
    </article>
  );
}

export default function ApplicationView({
  application: initialApplication,
  user,
  isUnderwriter,
  canEditContact,
  onBack,
  onDecisionComplete
}) {
  const [application, setApplication] = useState(initialApplication);
  const [assessment, setAssessment] = useState(null);
  const [assessmentError, setAssessmentError] = useState('');
  const [analysisBusy, setAnalysisBusy] = useState(false);
  const [analysisError, setAnalysisError] = useState('');
  const [decisionBusy, setDecisionBusy] = useState(false);
  const [actionError, setActionError] = useState('');
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState('');
  const [unavailable, setUnavailable] = useState(false);

  useEffect(() => {
    setApplication(initialApplication);
  }, [initialApplication]);

  useEffect(() => onSnapshot(
    doc(db, 'applications', initialApplication.id),
    snapshot => {
      if (snapshot.exists()) {
        setApplication({ ...snapshot.data(), id: snapshot.id });
      } else {
        setUnavailable(true);
      }
    },
    () => setUnavailable(true)
  ), [initialApplication.id]);

  const hasConsent = application.consent?.aiAnalysis === true || application.consent_aiAnalysis === true;
  const assessmentId = application.aiAssessment?.assessmentId;
  useEffect(() => {
    setAssessment(null);
    setAssessmentError('');
    if (!hasConsent || !assessmentId) return undefined;

    return onSnapshot(
      doc(db, 'applications', initialApplication.id, 'aiAssessments', assessmentId),
      snapshot => setAssessment(snapshot.exists() ? snapshot.data() : null),
      error => setAssessmentError(error.message)
    );
  }, [assessmentId, hasConsent, initialApplication.id]);

  const startAnalysis = async () => {
    setAnalysisBusy(true);
    setAnalysisError('');
    try {
      const token = await user.getIdToken();
      let response;
      try {
        response = await fetch(
          `${aiApiUrl}/applications/${encodeURIComponent(application.id)}/analysis`,
          { method: 'POST', headers: { Authorization: `Bearer ${token}` } }
        );
      } catch (error) {
        if (error instanceof TypeError) {
          throw new Error(
            `Could not reach the AI API at ${aiApiUrl}. Start it from the ai-engine folder with its virtual environment activated, and make sure WEB_APP_ORIGINS includes this web app's origin.`
          );
        }
        throw error;
      }
      const payload = await response.json();
      if (!response.ok) throw new Error(payload.detail || 'The AI service could not start the analysis.');
    } catch (error) {
      setAnalysisError(error.message);
    } finally {
      setAnalysisBusy(false);
    }
  };

  const saveChanges = async event => {
    event.preventDefault();
    const values = Object.fromEntries(new FormData(event.currentTarget));
    setSaving(true);
    setSaved('');
    setActionError('');
    try {
      if (isUnderwriter) values.brokerUid = await findTestBroker(values.brokerEmail);
      await updateDoc(doc(db, 'applications', application.id), values);
      setSaved(isUnderwriter ? 'Broker assigned' : 'Contact details saved');
    } catch (error) {
      setActionError(error.message);
    } finally {
      setSaving(false);
    }
  };

  const recordDecision = async (decision) => {
    const approved = decision === 'approve';
    const borrower = application.borrower || 'this applicant';
    const confirmation = approved
      ? `Approve the application for ${borrower}? This records the decision but does not mint a ledger note.`
      : `Deny the application for ${borrower}?`;
    if (!window.confirm(confirmation)) return;

    setDecisionBusy(true);
    setActionError('');
    try {
      await updateDoc(doc(db, 'applications', application.id), {
        status: approved ? 'Approved' : 'Declined',
        underwriterDecision: {
          decision: approved ? 'approved' : 'declined',
          decidedBy: user.uid,
          decidedAt: serverTimestamp()
        }
      });
      onDecisionComplete();
    } catch (error) {
      setActionError(`Could not save the underwriter decision: ${error.message}`);
    } finally {
      setDecisionBusy(false);
    }
  };

  const downloadAttachment = async (attachment) => {
    setActionError('');
    try {
      const file = await getBlob(ref(getStorage(), attachment.storagePath), 15 * 1024 * 1024);
      const url = URL.createObjectURL(file);
      const link = document.createElement('a');
      link.href = url;
      link.download = attachment.fileName || 'attachment';
      link.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (error) {
      setActionError(`Could not download attachment: ${error.message}`);
    }
  };

  const aiStatus = application.aiAssessment?.status;
  const analysisRunning = analysisBusy || aiStatus === 'running';
  const analysisComplete = aiStatus === 'assessed';
  const analysisButtonLabel = analysisRunning
    ? 'AI analysis running...'
    : aiStatus === 'error'
      ? 'Retry AI analysis'
      : 'Start AI analysis';

  const summary = application.aiAssessment || {};
  const submittedData = application.applicationData || application.mobileData
    || ('consent_aiAnalysis' in application ? application : null);
  const data = submittedData || {};
  const attachmentPrefix = `mortgageApplications/${application.createdBy}/${application.id}/`;
  const attachments = Array.isArray(application.documents)
    ? application.documents.filter(item => typeof item?.storagePath === 'string'
      && item.storagePath.startsWith(attachmentPrefix)
      && /^[^/]+$/.test(item.storagePath.slice(attachmentPrefix.length)))
    : [];
  const money = (value) => (value === '' || value == null || !Number.isFinite(Number(value))
    ? null
    : formatValue('amount', Number(value)));
  const submittedAt = application.timestamp?.toDate
    ? application.timestamp.toDate().toLocaleDateString('en-IE', { day: 'numeric', month: 'short', year: 'numeric' })
    : null;

  // facts the underwriter checks against the analysis, from the submitted form
  const accounts = Array.isArray(data.applicants)
    ? data.applicants.flatMap(person => Array.isArray(person?.bankAccounts) ? person.bankAccounts : [])
    : [];
  const balance = accounts.length && accounts.every(account => money(account?.balance))
    ? money(accounts.reduce((sum, account) => sum + Number(account.balance), 0)) : null;
  const loanFacts = [
    ['Bank balances', balance],
    ['Stamp duty', money(data.stampDuty)],
    ['Term', data.loanTermYears ? `${data.loanTermYears} years` : null],
    ['Rate', data.rateType === 'Fixed' && data.fixedTermYears ? `Fixed, ${data.fixedTermYears} years` : data.rateType],
    ['Repayment', data.repaymentType],
    ['Application type', data.applicationType],
    ['Applicants', data.applicationKind]
  ].filter(([, value]) => value);
  const propertyFacts = [
    ['Address', data.propertyAddress],
    ['Type', [data.propertyType, data.propertyStatus].filter(Boolean).join(', ')],
    ['BER', data.ber],
    ['Use', data.propertyUse]
  ].filter(([, value]) => value);

  // every agent's warnings in one list, tagged with the agent
  const reviewItems = (assessment?.agents || []).flatMap(agent => (agent.warnings || []).map(warning => ({
    agent: String(agent.agent || '').replace(/ Agent$/, ''),
    warning
  })));

  const verdictStats = [
    ['Proposed APR', 'apr_pct', summary.aprBasisPoints == null ? null : summary.aprBasisPoints / 100],
    ['DTI', 'dti', summary.dti],
    ['LTI', 'lti', summary.lti],
    ['LTV', 'ltv', summary.ltv]
  ].filter(([, , value]) => value != null);

  const factList = (facts) => (
    <dl className="fact-list">
      {facts.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}
    </dl>
  );

  if (unavailable) {
    return (
      <section className="application-view">
        <button type="button" className="application-view-back" onClick={onBack}>Back to applications</button>
        <p role="status">Application unavailable.</p>
      </section>
    );
  }

  return (
    <section className="application-view">
      <button type="button" className="application-view-back" onClick={onBack}>← Back to applications</button>
      <header className="application-view-heading">
        <div className="application-view-title">
          <div className="application-view-name">
            <h1>{application.borrower || 'Unnamed borrower'}</h1>
            <span className={`application-view-status ${getApplicationStatusClassName(application.status)}`}>
              {application.status || 'Applied'}
            </span>
          </div>
          <p className="application-view-subtitle">
            {[
              submittedAt ? `Submitted ${submittedAt}` : null,
              `ID ${application.id}`
            ].filter(Boolean).join(' · ')}
          </p>
        </div>
      </header>

      {actionError ? <p className="application-view-error" role="alert">{actionError}</p> : null}

      <dl className="case-metrics">
        {[
          ['Loan requested', money(application.loanRequested ?? data.loanAmount)],
          ['Purchase price', money(data.purchasePrice)],
          ['Loan / price', data.purchasePrice > 0 && money(application.loanRequested ?? data.loanAmount)
            ? Number((100 * (application.loanRequested ?? data.loanAmount) / data.purchasePrice).toFixed(2)) + '%' : null],
          ...(Array.isArray(data.applicants) ? data.applicants.flatMap((person, i) => {
            const suffix = data.applicants.length > 1 ? ' · ' + (i + 1) : '';
            return [['Gross annual salary' + suffix, money(person?.grossAnnualSalary)],
              ['Net monthly pay' + suffix, money(person?.netMonthlyPay)]];
          }) : [])
        ].filter(([, value]) => value).map(([label, value]) =>
          <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}
      </dl>
      <div className="application-layout">
        <div className="application-main">
          <section className="application-view-panel">
            <h2>Borrower contact</h2>
            {canEditContact ? (
              <form className="application-edit-form" onSubmit={saveChanges} onChange={() => setSaved('')}>
                <label>Email<input name="applicantEmail" type="email" required defaultValue={application.applicantEmail} /></label>
                <label>Phone<input name="phone" type="tel" required defaultValue={application.phone} /></label>
                <label>Location<input name="location" defaultValue={application.location} /></label>
                <div className="application-view-actions"><button disabled={saving} className="primary-button">Save changes</button></div>
              </form>
            ) : factList([['Email', application.applicantEmail], ['Phone', application.phone], ['Location', application.location || '—']])}
            {localRoles && isUnderwriter && (
              <details className="broker-details">
                <summary>{application.brokerEmail ? 'Broker · ' + application.brokerEmail : 'Assign broker'}</summary>
                <form className="assign-broker" onSubmit={saveChanges} onChange={() => setSaved('')}>
                  <label>Broker email<input type="email" name="brokerEmail" required defaultValue={application.brokerEmail} /></label>
                  <button className="secondary-button" disabled={saving}>Assign broker</button>
                </form>
              </details>
            )}
            {saved && <p role="status" className="success-message">{saved}</p>}
          </section>
          {hasConsent ? (
            <section className="application-view-panel ai-assessment-panel">
              <div className="application-view-section-heading">
                <div>
                  <h2>AI analysis</h2>
                  <p>Decision support only. The underwriter makes the final lending decision.</p>
                </div>
                {isUnderwriter && !localRoles && !analysisComplete ? (
                  <button
                    type="button"
                    className="primary-button start-analysis-button"
                    onClick={startAnalysis}
                    disabled={analysisRunning}
                  >
                    {analysisButtonLabel}
                  </button>
                ) : null}
              </div>
              {analysisRunning ? <p className="application-view-notice" role="status">Analysis is running. This may take a few minutes.</p> : null}
              {analysisError ? <p className="application-view-error" role="alert">{analysisError}</p> : null}
              {assessmentError ? <p className="application-view-error" role="alert">Could not load agent results: {assessmentError}</p> : null}
              {aiStatus === 'error' ? (
                <p className="application-view-error" role="alert">
                  The last analysis failed: {summary.reason || 'No error details were saved.'}
                </p>
              ) : null}
              {aiStatus === 'not_assessed' ? (
                <p className="application-view-notice">{summary.reason || 'The application was not assessed.'}</p>
              ) : null}
              {!aiStatus ? <p className="application-view-notice">{localRoles ? 'AI analysis is offline in the test portal.' : 'No AI assessment has been run for this application yet.'}</p> : null}

              {analysisComplete ? (
                <>
                  <div className="verdict">
                    <div className="verdict-headline">
                      <span className="verdict-label">Recommendation</span>
                      <strong>{formatValue('recommendation', summary.recommendation)}</strong>
                      {summary.riskRating ? (
                        <span className="verdict-risk">{formatValue('riskRating', summary.riskRating)} risk</span>
                      ) : null}
                    </div>
                    <dl className="verdict-stats">
                      {verdictStats.map(([label, key, value]) => (
                        <div key={label}><dt>{label}</dt><dd>{formatValue(key, value)}</dd></div>
                      ))}
                    </dl>
                  </div>

                  {reviewItems.length ? (
                    <div className="review-list">
                      <h3>Items to review <span>{reviewItems.length}</span></h3>
                      <ul>
                        {reviewItems.map(({ agent, warning }, index) => (
                          <li key={index}><span className="review-agent">{agent}</span>{warning}</li>
                        ))}
                      </ul>
                    </div>
                  ) : null}

                  {assessment ? (
                    <div className="agent-results">
                      {assessment.agents?.map(agent => <AgentCard key={agent.agent} agent={agent} />)}
                    </div>
                  ) : assessmentError ? null : assessmentId
                    ? <p className="application-view-notice">Loading detailed agent results...</p>
                    : <p className="application-view-notice">The assessment summary is available, but this record has no detailed agent report.</p>}
                  <p className="assessment-disclaimer">{summary.disclaimer}</p>
                </>
              ) : null}
            </section>
          ) : (
            <section className="application-view-panel no-consent-panel">
              <p>The applicant hasn’t consented to AI analysis.</p>
            </section>
          )}

          <section className="application-view-panel">
            {submittedData ? (
              <div className="application-submitted-data">
                <h2>Submitted application</h2>
                <SubmittedSections data={submittedData} />
              </div>
            ) : <p className="application-view-notice">No submitted form data on this record.</p>}
            {attachments.length > 0 ? (
              <>
                <h2>Supporting documents</h2>
                <ul>
                  {attachments.map(attachment => (
                    <li key={attachment.storagePath}>
                      <button type="button" className="secondary-button" onClick={() => downloadAttachment(attachment)}>
                        Download {attachment.title || attachment.fileName || 'attachment'}
                      </button>
                    </li>
                  ))}
                </ul>
              </>
            ) : null}
          </section>
        </div>

        <aside className="application-side">
          <section className="application-view-panel decision-panel">
            <h2>Underwriter decision</h2>
            {analysisComplete && summary.recommendation ? (
              <p>AI recommends <strong>{formatValue('recommendation', summary.recommendation).toLowerCase()}</strong></p>
            ) : <p>{application.status === 'Applied' ? 'Awaiting an underwriter’s decision' : application.status}</p>}
            {isUnderwriter && application.status === 'Applied' ? <div className="application-view-actions">
              <button type="button" className="approve-button" onClick={() => recordDecision('approve')} disabled={decisionBusy}>
                Approve
              </button>
              <button type="button" className="deny-button" onClick={() => recordDecision('deny')} disabled={decisionBusy}>
                Deny
              </button>
            </div> : null}
          </section>

          {loanFacts.length ? (
            <section className="application-view-panel facts-panel">
              <h2>Loan</h2>
              {factList(loanFacts)}
            </section>
          ) : null}

          {propertyFacts.length ? (
            <section className="application-view-panel facts-panel">
              <h2>Property</h2>
              {factList(propertyFacts)}
            </section>
          ) : null}
        </aside>
      </div>
    </section>
  );
}
