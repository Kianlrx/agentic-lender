import React, { Suspense, lazy, useRef, useState, useEffect } from 'react';
import './App.css';
import { auth, db, localRoles, provisionTestRole } from './firebase';
import { Applications, Portfolio } from './Applications';
import ApplicationView from './ApplicationView';
import {
  createUserWithEmailAndPassword,
  EmailAuthProvider,
  onIdTokenChanged,
  reauthenticateWithCredential,
  signInWithEmailAndPassword,
  signOut,
  updatePassword
} from 'firebase/auth';
import { collection, doc, onSnapshot, query, serverTimestamp, setDoc, where } from 'firebase/firestore';

const MortgageApplication = lazy(() => import('./MortgageApplication'));

const emptySearch = {
  borrower: '',
  applicantEmail: '',
  phone: '',
  location: '',
  minimumAmount: '',
  maximumAmount: '',
  fromDate: '',
  toDate: ''
};

const inputStyle = {
  boxSizing: 'border-box',
  width: '100%'
};

const fieldStyle = { display: 'grid', gap: '8px', marginBottom: '16px' };

const panelStyle = {
  background: 'var(--panel-bg)',
  padding: '1.5rem',
  borderRadius: '12px',
  border: '1px solid var(--border)',
  marginBottom: '1.5rem',
  boxShadow: 'var(--panel-shadow)'
};

const getApplicationDate = (timestamp) => {
  const date = timestamp?.toDate ? timestamp.toDate() : timestamp ? new Date(timestamp) : null;
  return date && !Number.isNaN(date.getTime()) ? date.toISOString().slice(0, 10) : '';
};

const getErrorMessage = (error) => error instanceof Error ? error.message : 'An unexpected error occurred.';

export default function App() {
  const [user, setUser] = useState(null);
  const [role, setRole] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [authMode, setAuthMode] = useState('login');
  const [registrationRole, setRegistrationRole] = useState('applicant');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [authError, setAuthError] = useState('');
  const [authBusy, setAuthBusy] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [pipeline, setPipeline] = useState([]);
  const [pipelineLoading, setPipelineLoading] = useState(false);
  const [pipelineError, setPipelineError] = useState('');
  const [mortgageSubmitting, setMortgageSubmitting] = useState(false);
  const [mortgageSubmitError, setMortgageSubmitError] = useState('');
  const mortgageSubmittingRef = useRef(false);
  const [page, setPage] = useState('pipeline');
  const [applicationReturnPage, setApplicationReturnPage] = useState('pipeline');
  const [searchFields, setSearchFields] = useState(emptySearch);
  const [submittedSearch, setSubmittedSearch] = useState(null);
  const [selectedApplication, setSelectedApplication] = useState(null);
  const [applicationActionSuccess, setApplicationActionSuccess] = useState('');
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [profileBusy, setProfileBusy] = useState(false);
  const [profileError, setProfileError] = useState('');
  const [profileSuccess, setProfileSuccess] = useState('');
  const [systemPrefersDark, setSystemPrefersDark] = useState(
    () => window.matchMedia('(prefers-color-scheme: dark)').matches
  );
  const [themeOverride, setThemeOverride] = useState(null);
  const theme = themeOverride || (systemPrefersDark ? 'dark' : 'light');
  const isApplicant = role === 'applicant';
  const isStaff = role === 'broker' || role === 'underwriter';
  const canSubmit = isApplicant || (localRoles && role === 'underwriter');
  const canTrack = localRoles && isApplicant;
  const canOpenSelectedApplication = selectedApplication
    && pipeline.some(application => application.id === selectedApplication.id);

  useEffect(() => {
    const colorScheme = window.matchMedia('(prefers-color-scheme: dark)');
    const updateSystemPreference = (event) => setSystemPrefersDark(event.matches);
    colorScheme.addEventListener('change', updateSystemPreference);
    return () => colorScheme.removeEventListener('change', updateSystemPreference);
  }, []);

  useEffect(() => {
    let revision = 0;
    let identity;
    const unsubscribe = onIdTokenChanged(auth, async (currentUser) => {
      const currentRevision = ++revision;
      try {
        const token = currentUser ? await currentUser.getIdTokenResult() : null;
        if (currentRevision !== revision) return;
        const nextRole = token ? token.claims.role ?? 'applicant' : null;
        const nextIdentity = JSON.stringify([currentUser?.uid, nextRole]);
        if (identity !== nextIdentity) {
          identity = nextIdentity;
          setSearchFields(emptySearch);
          setProfileError('');
          setProfileSuccess('');
          setCurrentPassword('');
          setNewPassword('');
          setConfirmPassword('');
          setPipeline([]);
          setSelectedApplication(null);
          setSubmittedSearch(null);
          setApplicationActionSuccess('');
          setMortgageSubmitError('');
          setPage(nextRole === 'applicant' ? 'submit' : 'pipeline');
        }
        setUser(currentUser);
        setRole(nextRole);
      } catch (error) {
        if (currentRevision !== revision) return;
        identity = undefined;
        setUser(currentUser);
        setRole(null);
        setPipeline([]);
        setSelectedApplication(null);
        setAuthError(error.message);
      } finally {
        if (currentRevision === revision) setAuthLoading(false);
      }
    });
    return () => {
      revision++;
      unsubscribe();
    };
  }, []);

  useEffect(() => {
    if (!user || (!isStaff && !canTrack)) {
      setPipeline([]);
      setPipelineLoading(false);
      return;
    }

    setPipelineLoading(true);
    setPipelineError('');

    const applications = collection(db, 'applications');
    const pipelineQuery = role === 'broker'
      ? query(applications, where('brokerUid', '==', user.uid))
      : canTrack ? query(applications, where('createdBy', '==', user.uid)) : applications;
    const unsubscribe = onSnapshot(pipelineQuery, { includeMetadataChanges: true }, (querySnapshot) => {
      setPipeline(querySnapshot.metadata.fromCache ? [] :
        querySnapshot.docs.map(doc => ({ ...doc.data(), id: doc.id }))
          .sort((a, b) => getApplicationDate(b.timestamp).localeCompare(getApplicationDate(a.timestamp))));
      if (querySnapshot.metadata.fromCache) return;
      setPipelineLoading(false);
      setPipelineError('');
    }, (error) => {
      console.error("Error reading from Firebase:", error);
      setPipeline([]);
      setPipelineError(error.message);
      setPipelineLoading(false);
    });

    return unsubscribe;
  }, [user, role, isStaff, canTrack]);

  const handleAuthSubmit = async (e) => {
    e.preventDefault();
    setAuthError('');
    if (authBusy) return;
    setAuthBusy(true);
    try {
      if (authMode === 'register') {
        const account = await createUserWithEmailAndPassword(auth, email, password);
        if (localRoles) {
          try {
            await provisionTestRole(account.user, registrationRole);
          } catch (error) {
            await account.user.delete().catch(() => signOut(auth));
            throw error;
          }
        }
      } else {
        await signInWithEmailAndPassword(auth, email, password);
      }
      setPassword('');
      setShowPassword(false);
    } catch (error) {
      setAuthError(error.message);
    } finally {
      setAuthBusy(false);
    }
  };

  const handleSignOut = async () => {
    if (page === 'application' && !window.confirm('Leave this application? Your entered details will be lost.')) return;
    setAuthError('');
    try {
      await signOut(auth);
      setAuthMode('login');
      setRegistrationRole('applicant');
      setShowPassword(false);
      setEmail('');
    } catch (error) {
      setAuthError(error.message);
    }
  };

  const handleMortgageSubmit = async (applicationData) => {
    if (mortgageSubmittingRef.current) return;

    mortgageSubmittingRef.current = true;
    setMortgageSubmitting(true);
    setMortgageSubmitError('');
    const applicationRef = doc(collection(db, 'applications'));
    try {
      const primaryApplicant = applicationData.applicants[0];
      await setDoc(applicationRef, {
        borrower: primaryApplicant.legalName.trim(),
        applicantEmail: primaryApplicant.email.trim(),
        phone: primaryApplicant.phone.trim(),
        location: applicationData.eircode || applicationData.propertyAddress || '',
        loanRequested: applicationData.loanAmount,
        status: 'Applied',
        timestamp: serverTimestamp(),
        createdBy: user.uid,
        applicationData,
        consent: { aiAnalysis: applicationData.declarations.aiAnalysis },
        documents: []
      });

      setApplicationActionSuccess('Application submitted');
      setPage(isApplicant ? 'submit' : 'pipeline');
    } catch (error) {
      console.error('Error submitting mortgage application:', error);
      setMortgageSubmitError(
        error.code === 'permission-denied'
          ? 'Firebase denied this submission. Check the Firestore rules for mortgage applications.'
          : `Could not submit application: ${getErrorMessage(error)}`
      );
    } finally {
      mortgageSubmittingRef.current = false;
      setMortgageSubmitting(false);
    }
  };

  const openApplication = (application, returnPage) => {
    setSelectedApplication(application);
    setApplicationReturnPage(returnPage);
    setPage('application_view');
    setApplicationActionSuccess('');
  };

  const handleSearch = (e) => {
    e.preventDefault();
    setSubmittedSearch(searchFields);
    setSelectedApplication(null);
  };

  const handlePasswordChange = async (e) => {
    e.preventDefault();
    setProfileError('');
    setProfileSuccess('');

    if (!user?.email) {
      setProfileError('A signed-in email account is required to change the password.');
      return;
    }
    if (!user.providerData.some(provider => provider.providerId === 'password')) {
      setProfileError('This account does not use an email-and-password sign-in. Change its password through its identity provider.');
      return;
    }
    if (newPassword.length < 6) {
      setProfileError('The new password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setProfileError('The new passwords do not match.');
      return;
    }

    setProfileBusy(true);
    try {
      const credential = EmailAuthProvider.credential(user.email, currentPassword);
      await reauthenticateWithCredential(user, credential);
      await updatePassword(user, newPassword);
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setProfileSuccess('Password updated successfully.');
    } catch (error) {
      console.error('Error updating account password:', error);
      setProfileError(`Could not update password: ${getErrorMessage(error)}`);
    } finally {
      setProfileBusy(false);
    }
  };

  const filteredApplications = submittedSearch ? pipeline.filter(application => {
    const matchesText = (value, search) =>
      !search || String(value || '').toLowerCase().includes(search.trim().toLowerCase());
    const amount = Number(application.loanRequested);
    const date = getApplicationDate(application.timestamp);

    return matchesText(application.borrower, submittedSearch.borrower)
      && matchesText(application.applicantEmail, submittedSearch.applicantEmail)
      && matchesText(application.phone, submittedSearch.phone)
      && matchesText(application.location, submittedSearch.location)
      && (!submittedSearch.minimumAmount || amount >= Number(submittedSearch.minimumAmount))
      && (!submittedSearch.maximumAmount || amount <= Number(submittedSearch.maximumAmount))
      && (!submittedSearch.fromDate || (date && date >= submittedSearch.fromDate))
      && (!submittedSearch.toDate || (date && date <= submittedSearch.toDate));
  }) : [];

  const activePage = page === 'application_view' ? applicationReturnPage
    : page === 'application' ? (isApplicant ? 'submit' : 'pipeline') : page;
  const startApplication = () => {
    setApplicationActionSuccess('');
    setPage('application');
  };

  return (
    <div
      className={!user || authBusy ? 'auth-screen' : `app-screen theme-${theme}`}
    >
      {authLoading ? <p>Checking your sign-in status...</p> : null}

      {!authLoading && (!user || authBusy) ? (
        <main className="auth-layout">
          <form onSubmit={handleAuthSubmit} className="auth-card">
            <section className="auth-intro">
              <div className="app-brand"><img src="/favicon.png" alt="" />Agentic Lender</div>
              <div>
                <h1>Mortgage portal</h1>
                <p>Submit a mortgage application or review a case in your workspace.</p>
              </div>
              <svg className="roofline" aria-hidden="true" viewBox="0 0 400 164" fill="none" stroke="currentColor">
                <circle cx="288" cy="50" r="32" fill="#c5a572" stroke="none" />
                {[ -54, 46, 146, 246, 346 ].map((x, i) => (
                  <g key={x} transform={`translate(${x} ${i === 2 ? 0 : 20})`} fill="#172b42">
                    <path d="M66 56V24h12v40M0 164V74L50 32l50 42v90M-4 71l54-46 54 46M0 79h100" />
                    <path d="M16 164v-30a12 12 0 0 1 24 0v30M16 136h24M21 164v-24h14v24" />
                    {[[16,89],[58,89],[58,124]].map(([left,top]) => (
                      <g key={left + '-' + top} transform={`translate(${left} ${top})`}>
                        <rect width="24" height="23" fill={i === 2 ? '#287d78' : '#203e54'} />
                        <path d="M12 0v23M0 10h24M-3 24h30" />
                      </g>
                    ))}
                    <circle cx="50" cy="58" r="7" />
                  </g>
                ))}
              </svg>
            </section>
            <section className="auth-fields">
              <h2>{authMode === 'register' ? 'Create account' : 'Sign in'}</h2>
              {localRoles && authMode === 'register' && (
                <fieldset className="role-picker" disabled={authBusy}>
                  <legend>Account type</legend>
                  <div>
                    {['Applicant', 'Broker', 'Underwriter'].map(label => (
                      <label key={label}>
                        <input type="radio" name="role" value={label.toLowerCase()}
                          checked={registrationRole === label.toLowerCase()}
                          onChange={event => setRegistrationRole(event.target.value)} />
                        <span>{label}</span>
                      </label>
                    ))}
                  </div>
                </fieldset>
              )}
              <label className="auth-field">
                <span>Email</span>
                <input
                  type="email"
                  autoComplete="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="name@example.com"
                  required
                />
              </label>
              <label className="auth-field">
                <span>Password</span>
                <input
                  type={showPassword ? 'text' : 'password'}
                  autoComplete={authMode === 'register' ? 'new-password' : 'current-password'}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder={authMode === 'register' ? 'Create a password' : 'Enter your password'}
                  minLength={6}
                  required
                />
              </label>
              <label className="auth-show-password">
                <input type="checkbox" checked={showPassword} onChange={e => setShowPassword(e.target.checked)} />
                <span>Show password</span>
              </label>
              {authError ? <p role="alert" className="auth-error">{authError}</p> : null}
              <div className="auth-actions">
                <button
                  type="button"
                  className="auth-switch" disabled={authBusy}
                  onClick={() => {
                    setAuthMode(authMode === 'register' ? 'login' : 'register');
                    setAuthError('');
                    setPassword('');
                  }}
                >
                  {authMode === 'register' ? 'Sign in instead' : 'Create account'}
                </button>
                <button type="submit" className="auth-submit" disabled={authBusy}>
                  {authBusy ? 'Please wait...' : authMode === 'register' ? 'Create account' : 'Sign in'}
                </button>
              </div>
            </section>
          </form>
          {localRoles && <footer>Local test environment · Firebase emulators</footer>}
        </main>
      ) : null}

      {user && !authBusy ? (
        <div className="app-shell">
          <aside className="app-sidebar">
            <div className="app-brand">
              <img src="/favicon.png" alt="" />
              <span>Agentic Lender</span>
            </div>
            <nav aria-label="Main navigation" className="app-navigation">
              {[
                ...(isStaff ? [['pipeline', 'Pipeline'], ['search', 'Search']] : []),
                ...(isApplicant ? [['submit', 'My applications']] : []),
                ['profile', 'Profile']
              ].map(([pageId, label]) => (
                <a
                  key={pageId}
                  href={`#${pageId}`}
                  aria-current={activePage === pageId ? 'page' : undefined}
                  aria-label={label}
                  title={label}
                  onClick={(event) => {
                    event.preventDefault();
                    if (page === 'application' && !window.confirm('Leave this application? Your entered details will be lost.')) {
                      return;
                    }
                    setPage(pageId);
                    setSelectedApplication(null);
                  }}
                  className={`navigation-link${activePage === pageId ? ' is-active' : ''}`}
                >
                  <svg
                    aria-hidden="true"
                    focusable="false"
                    viewBox="0 0 24 24"
                    className="navigation-icon"
                  >
                    {pageId === 'pipeline' || pageId === 'submit' ? (
                      <path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z" />
                    ) : null}
                    {pageId === 'search' ? (
                      <>
                        <circle cx="10.8" cy="10.8" r="6.8" />
                        <path d="m16 16 5 5" />
                      </>
                    ) : null}
                    {pageId === 'profile' ? (
                      <>
                        <circle cx="12" cy="8" r="4" />
                        <path d="M4.5 21a7.5 7.5 0 0 1 15 0" />
                      </>
                    ) : null}
                  </svg>
                  <span className="navigation-label">{label}</span>
                </a>
              ))}
            </nav>
            <div className="sidebar-footer">
              <strong>{role}{localRoles && ' · Test'}</strong>
              <span className="sidebar-user" title={user.email || ''}>{user.email}</span>
              <button type="button" onClick={handleSignOut} className="sign-out-button">Sign out</button>
            </div>
          </aside>
          <main className="app-content">
          {authError ? <p role="alert" className="error-message">{authError}</p> : null}

          {(isApplicant && page === 'submit' || isStaff && page === 'pipeline') && (
            <section>
              <header className="pipeline-heading-row">
                <div>
                  <h2>{isApplicant ? 'My applications' : 'Mortgage applications'}</h2>
                  <p>{isApplicant ? 'Apply for a mortgage' + (canTrack ? ' or check your application status.' : '.')
                    : role === 'broker' ? 'Applications assigned to you' : 'All submitted applications'}</p>
                </div>
                {canSubmit && <button className="primary-button" onClick={startApplication}>New application</button>}
              </header>
              {applicationActionSuccess && <p role="status" className="success-message">{applicationActionSuccess}</p>}
              {pipelineError && <p role="alert" className="error-message">{pipelineError}</p>}
              {pipelineLoading && <p role="status">Loading applications…</p>}
              {!pipelineLoading && !pipelineError && (isStaff || canTrack) && (
                <>
                  {isStaff && <Portfolio records={pipeline} />}
                  <Applications records={pipeline} title={isApplicant ? 'Application progress' : 'Applications by date'}
                    onOpen={isStaff ? item => openApplication(item, 'pipeline') : undefined} />
                </>
              )}
            </section>
          )}

          {canSubmit && page === 'application' ? (
            <Suspense fallback={<p className="muted-message">Loading mortgage application...</p>}>
              <MortgageApplication
                onCancel={() => {
                  if (!window.confirm('Exit this application? Your entered details will be lost.')) return;
                  setMortgageSubmitError('');
                  setPage(isApplicant ? 'submit' : 'pipeline');
                }}
                onSubmit={handleMortgageSubmit}
                submitting={mortgageSubmitting}
                error={mortgageSubmitError}
              />
            </Suspense>
          ) : null}

          {isStaff && page === 'search' ? (
            <section>
              <h2 className="page-heading">Search applications</h2>
              <form onSubmit={handleSearch} style={panelStyle}>
                <div className="form-grid">
                  {[
                    ['borrower', 'Borrower name'],
                    ['applicantEmail', 'Email'],
                    ['phone', 'Phone number'],
                    ['location', 'Location']
                  ].map(([key, label]) => (
                    <label key={key} style={fieldStyle}>{label}
                      <input type="search" value={searchFields[key]} onChange={e => setSearchFields({ ...searchFields, [key]: e.target.value })} style={inputStyle} />
                    </label>
                  ))}
                  <label style={fieldStyle}>Minimum amount (€)
                    <input type="number" min="0" value={searchFields.minimumAmount} onChange={e => setSearchFields({ ...searchFields, minimumAmount: e.target.value })} style={inputStyle} />
                  </label>
                  <label style={fieldStyle}>Maximum amount (€)
                    <input type="number" min="0" value={searchFields.maximumAmount} onChange={e => setSearchFields({ ...searchFields, maximumAmount: e.target.value })} style={inputStyle} />
                  </label>
                  <label style={fieldStyle}>From date
                    <input type="date" value={searchFields.fromDate} onChange={e => setSearchFields({ ...searchFields, fromDate: e.target.value })} style={inputStyle} />
                  </label>
                  <label style={fieldStyle}>To date
                    <input type="date" value={searchFields.toDate} onChange={e => setSearchFields({ ...searchFields, toDate: e.target.value })} style={inputStyle} />
                  </label>
                </div>
                <button type="submit" className="primary-button">Search</button>
              </form>
              {pipelineError ? <p role="alert" className="error-message">Could not load applications: {pipelineError}</p> : null}
              {pipelineLoading ? <p className="muted-message">Loading applications...</p> : null}
              {!pipelineLoading && submittedSearch && !selectedApplication ? (
                <Applications title={`Results (${filteredApplications.length})`} records={filteredApplications}
                  onOpen={item => openApplication(item, 'search')} />
              ) : null}
            </section>
          ) : null}

          {isStaff && page === 'application_view' && !canOpenSelectedApplication ? (
            <section>
              <p role="status">{pipelineLoading ? 'Checking application access...' : 'Application unavailable.'}</p>
              <button type="button" className="secondary-button" onClick={() => {
                setSelectedApplication(null);
                setPage(applicationReturnPage);
              }}>Back to applications</button>
            </section>
          ) : null}

          {isStaff && page === 'application_view' && canOpenSelectedApplication ? (
            <ApplicationView
              application={selectedApplication}
              user={user}
              canEditContact={localRoles && role === 'broker'}
              isUnderwriter={role === 'underwriter'}
              onBack={() => {
                setSelectedApplication(null);
                setPage(applicationReturnPage);
              }}
              onDecisionComplete={() => {
                setSelectedApplication(null);
                setPage('pipeline');
              }}
            />
          ) : null}

          {page === 'profile' ? (
            <section>
              <h2 className="page-heading">Profile</h2>
              <div className="theme-panel">
                <div>
                  <h3>Appearance</h3>
                  <p>Light or dark mode follows your browser until you change it.</p>
                </div>
                <button
                  type="button"
                  role="switch"
                  aria-checked={theme === 'dark'}
                  aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} mode`}
                  className={`theme-switch ${theme === 'dark' ? 'is-dark' : ''}`}
                  onClick={() => setThemeOverride(theme === 'dark' ? 'light' : 'dark')}
                >
                  <span className="theme-switch-thumb" />
                  <span>{theme === 'dark' ? 'Dark' : 'Light'}</span>
                </button>
              </div>
              <div style={panelStyle} className="profile-card">
                <h3>Account information</h3>
                <p><strong>Email:</strong> {user.email || 'Unavailable'}</p>
                <p className="role-name"><strong>Account type:</strong> {role}</p>
              </div>
              <form onSubmit={handlePasswordChange} style={panelStyle} className="password-form">
                <h3>Change password</h3>
                <label style={fieldStyle}>Current password<input type="password" autoComplete="current-password" value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} style={inputStyle} required /></label>
                <label style={fieldStyle}>New password<input type="password" autoComplete="new-password" minLength={6} value={newPassword} onChange={e => setNewPassword(e.target.value)} style={inputStyle} required /></label>
                <label style={fieldStyle}>Confirm new password<input type="password" autoComplete="new-password" minLength={6} value={confirmPassword} onChange={e => setConfirmPassword(e.target.value)} style={inputStyle} required /></label>
                <button type="submit" disabled={profileBusy} className="primary-button">{profileBusy ? 'Updating...' : 'Update password'}</button>
                {profileError ? <p role="alert" className="error-message">{profileError}</p> : null}
                {profileSuccess ? <p role="status" className="success-message">{profileSuccess}</p> : null}
              </form>
            </section>
          ) : null}
          </main>
        </div>
      ) : null}
    </div>
  );
}
