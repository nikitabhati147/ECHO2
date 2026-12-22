import { api, el, form, when } from './lib.js';

const main = document.getElementById('main');
// The token sits after the #, which browsers never send to servers, so it stays out of access logs.
const path = () => `/replies/${encodeURIComponent(location.hash.slice(1))}`;

function show(...nodes) {
  main.replaceChildren(...nodes);
}

async function load() {
  try {
    const p = await api('GET', path());
    document.title = `Reply: ${p.title}`;
    const reply = (action, done) => async ({ message }) => {
      await api('POST', path(), { action, message });
      show(el('h1', {}, 'Thank you'), el('p', {}, done),
        el('p', {}, el('a', { href: `/#/problem/${p.problemId}` }, 'See the problem on Echo')));
    };
    const message = { name: 'message', tag: 'textarea', required: true, maxlength: 400, hint: 'Shown publicly on the problem.' };
    show(
      el('div', { class: 'intro' },
        el('h1', {}, p.title),
        el('p', {}, `${p.voiceCount} people in ${p.locality} are waiting for a reply from ${p.authorityName}.`)),
      el('div', { class: 'panel' }, el('p', { class: 'text' }, p.description),
        el('p', { class: 'state' }, `${p.acknowledged ? 'Resolve' : 'Reply'} by ${when(p.respondBy)}`)),
      ...(p.acknowledged ? [] : [el('section', { class: 'panel' }, el('h2', {}, 'We are working on it'),
        form([{ ...message, label: 'What happens next?' }], 'Acknowledge',
          reply('ACKNOWLEDGE', 'You have more time to fix this. Use the same link when it is done.')))]),
      el('section', { class: 'panel' }, el('h2', {}, 'It is fixed'),
        form([{ ...message, label: 'What was done?' }], 'Mark as resolved',
          reply('RESOLVE', 'The person who reported it can check your fix.'))));
  } catch (error) {
    show(el('h1', {}, error.status === 404 ? 'This link is no longer active' : 'This page could not load'),
      el('p', {}, error.status === 404
        ? 'The problem was already resolved, or it has moved on to the next level.' : error.message));
  }
}

window.addEventListener('hashchange', load);
load();
