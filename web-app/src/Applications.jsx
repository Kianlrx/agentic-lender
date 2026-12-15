import React from 'react';
import { getApplicationStatusClassName } from './ApplicationView';

const euro = new Intl.NumberFormat('en-IE', {
  style: 'currency', currency: 'EUR', maximumFractionDigits: 0
});

function submittedDate(timestamp) {
  const date = timestamp?.toDate?.() ?? new Date(timestamp || '');
  return Number.isNaN(date.getTime()) ? '—' :
    date.toLocaleDateString('en-IE', { day: 'numeric', month: 'short', year: 'numeric' });
}

export function Portfolio({ records }) {
  const count = status => records.filter(item => getApplicationStatusClassName(item.status) === status).length;
  const total = records.reduce((sum, item) => sum + (Number(item.loanRequested) || 0), 0);
  return (
    <dl className="portfolio">
      <div><dt>Applications</dt><dd>{records.length}</dd></div>
      <div><dt>Awaiting review</dt><dd>{count('is-applied') + count('is-review')}</dd></div>
      <div><dt>Approved</dt><dd>{count('is-approved')}</dd></div>
      <div><dt>Total requested</dt><dd>{euro.format(total)}</dd></div>
    </dl>
  );
}

export function Applications({ records, onOpen, title }) {
  return (
    <section className="register">
      <h3>{title}</h3>
      {!records.length ? <p className="empty-row">No applications to show</p> : (
        <table>
          <thead>
            <tr><th>Borrower</th><th>Location</th><th>Submitted</th><th>Loan requested</th><th>Status</th></tr>
          </thead>
          <tbody>
            {records.map(item => {
              const name = item.borrower || 'Unnamed borrower';
              const amount = Number(item.loanRequested);
              return (
                <tr key={item.id}>
                  <td>{onOpen ? <button onClick={() => onOpen(item)}>{name}</button> : <strong>{name}</strong>}
                    <small>{item.applicantEmail}</small>
                  </td>
                  <td>{item.location || '—'}</td>
                  <td>{submittedDate(item.timestamp)}</td>
                  <td>{item.loanRequested !== '' && item.loanRequested != null && Number.isFinite(amount) ? euro.format(amount) : '—'}</td>
                  <td><span className={`application-status ${getApplicationStatusClassName(item.status)}`}>
                    {item.status || 'Applied'}
                  </span></td>
                </tr>
              );
            })}
          </tbody>
        </table>
      )}
    </section>
  );
}
