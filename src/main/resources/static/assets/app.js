import { api, el, form, session, toast, when } from './lib.js';

const main = document.getElementById('main');
const CATEGORIES = { ENVIRONMENT: 'Environment', INFRASTRUCTURE: 'Infrastructure', EDUCATION: 'Education', HEALTH: 'Health', SAFETY: 'Safety', OTHER: 'Other' };
const LEVELS = [['LEVEL_1', 'Responsible party'], ['LEVEL_2', 'Local government'], ['LEVEL_3', 'NGOs']];
const isFinished = (p) => p.status === 'RESOLVED' || p.status === 'CLOSED';

let config = { voiceThreshold: 25, demo: false };
let feedFilter = { category: '', locality: '' };
let returnTo = '#/';
let visit = 0; // goes up on every navigation, so a slow answer can't draw over a newer page
let refreshTimer;

// ---------- pieces ----------

function drawNav() {
  const user = session.get()?.user;
  document.getElementById('nav').replaceChildren(
    ...(config.demo ? [el('a', { href: '#/inbox' }, 'Demo inbox')] : []),
    el('a', { href: '#/new' }, 'Report a problem'),
    user
      ? el('button', { onclick() { session.clear(); drawNav(); route(); } }, `Log out ${user.displayName}`)
      : el('a', { href: '#/login' }, 'Log in'));
}

/** Shows how far the problem has climbed. `reached` is the highest level contacted so far. */
function ladder(problem, reached) {
  const current = LEVELS.findIndex(([status]) => status === problem.status);
  const top = Math.max(current, reached);
  return el('ol', { class: 'ladder', 'aria-label': 'Who has been contacted' }, LEVELS.map(([, label], i) => {
    const solved = problem.status === 'RESOLVED' && i === top;
    const state = solved ? 'solved' : i === current ? 'now' : i <= top ? 'past' : '';
    const words = { solved: 'resolved it', now: 'has it now', past: 'contacted' }[state];
    return el('li', { class: state }, label, words && el('br'), words);
  }));
}

function statusLine(p) {
  if (p.status === 'OPEN') {
    const missing = Math.max(config.voiceThreshold - p.voiceCount, 1);
    return el('div', {},
      el('meter', { min: 0, max: config.voiceThreshold, value: p.voiceCount, 'aria-label': 'Voices so far' }),
      el('p', { class: 'small soft' }, `${missing} more ${missing === 1 ? 'voice' : 'voices'} and Echo contacts the responsible party.`));
  }
  if (p.status === 'RESOLVED') return el('p', { class: 'state good' }, `Resolved by ${p.currentAuthority}`);
  if (p.status === 'CLOSED') return el('p', { class: 'state' }, 'Closed. No level fixed it in time.');
  return el('p', { class: 'state' }, p.acknowledged
    ? `${p.currentAuthority} is working on it, due ${when(p.respondBy)}`
    : `Waiting for ${p.currentAuthority} until ${when(p.respondBy)}`);
}

function voiceButton(p, voiced, onDone) {
  return el('button', {
    class: voiced ? 'main voiced' : 'main', 'aria-pressed': String(voiced), disabled: isFinished(p),
    async onclick(event) {
      if (!session.get()) return askToLogIn();
      const button = event.currentTarget;
      button.disabled = true;
      try {
        await api(voiced ? 'DELETE' : 'PUT', `/problems/${p.id}/voice`);
        await onDone();
      } catch (error) {
        toast(error.message);
        button.disabled = false;
      }
    },
  }, voiced ? 'You voiced this' : 'Add my voice');
}

function askToLogIn() {
  returnTo = location.hash || '#/';
  location.hash = '#/login';
}

async function myVoices(problems) {
  if (!session.get() || !problems.length) return new Set();
  return new Set(await api('GET', `/voices/mine?problemIds=${problems.map((p) => p.id).join(',')}`));
}

function facts(p) {
  return el('p', { class: 'small soft' }, `${CATEGORIES[p.category]} in ${p.locality}. Reported by ${p.author.displayName}, ${when(p.createdAt)}`);
}

const voices = (p) => el('span', {}, el('strong', {}, String(p.voiceCount)), p.voiceCount === 1 ? ' voice' : ' voices');

// ---------- pages: each returns the elements to show ----------

function card(p, voiced) {
  const node = el('article', { class: 'panel' },
    el('div', {}, el('h2', {}, el('a', { href: `#/problem/${p.id}` }, p.title)), facts(p)),
    el('p', { class: 'text clip' }, p.description),
    statusLine(p),
    el('div', { class: 'row' }, voiceButton(p, voiced, async () => {
      const fresh = await api('GET', `/problems/${p.id}`);
      if (p.status === 'OPEN' && fresh.status !== 'OPEN') toast(`That was enough voices. ${fresh.currentAuthority} has been contacted.`);
      const next = card(fresh, !voiced);
      node.replaceWith(next);
      next.querySelector('button').focus();
    }), voices(p)));
  return node;
}

async function feedPage() {
  const list = el('div', { class: 'feed' });
  const more = el('button', { class: 'plain', onclick: () => load(page + 1) }, 'Show more');
  let page = 0;
  let request = 0;

  async function load(number) {
    const mine = ++request;
    more.disabled = true;
    try {
      const query = new URLSearchParams({ page: number, size: 10 });
      if (feedFilter.category) query.set('category', feedFilter.category);
      if (feedFilter.locality.trim()) query.set('locality', feedFilter.locality.trim());
      const result = await api('GET', `/problems?${query}`);
      const voiced = await myVoices(result.items);
      if (mine !== request) return; // the filter changed while we waited
      page = number;
      const cards = result.items.map((p) => card(p, voiced.has(p.id)));
      if (number === 0) list.replaceChildren(...cards); else list.append(...cards);
      if (!result.totalItems) {
        list.replaceChildren(el('p', {}, 'No problems match. ', el('a', { href: '#/new' }, 'Report the first one')));
      }
      more.hidden = !result.hasNext;
    } catch (error) {
      if (mine === request) list.replaceChildren(el('p', { class: 'error' }, error.message));
    } finally {
      more.disabled = false;
    }
  }

  const category = el('select', { onchange(e) { feedFilter.category = e.target.value; load(0); } },
    el('option', { value: '' }, 'All'), Object.entries(CATEGORIES).map(([value, text]) => el('option', { value }, text)));
  category.value = feedFilter.category;
  const place = el('input', { value: feedFilter.locality, placeholder: 'Everywhere', onchange(e) { feedFilter.locality = e.target.value; load(0); } });
  await load(0);
  return [
    el('div', { class: 'intro' },
      el('h1', {}, 'Local problems, pushed until someone acts'),
      el('p', {}, `When ${config.voiceThreshold} people voice a problem, Echo contacts whoever is responsible. If they stay silent, it goes to local government, then to NGOs.`)),
    el('div', { class: 'filters' }, el('label', {}, 'Category', category), el('label', {}, 'Place', place)),
    list, more];
}

async function problemPage(id) {
  const [p, timeline] = await Promise.all([api('GET', `/problems/${id}`), api('GET', `/problems/${id}/timeline`)]);
  const voiced = (await myVoices([p])).has(p.id);
  const reached = Math.max(-1, ...timeline.map((e) => LEVELS.findIndex(([status]) => status === e.to)));
  const canDispute = p.status === 'RESOLVED' && session.get()?.user.id === p.author.id && reached < LEVELS.length - 1;

  if (!isFinished(p)) refreshWhenChanged(id, JSON.stringify([p, timeline]));
  return [
    el('p', {}, el('a', { href: '#/' }, 'All problems')),
    el('div', { class: 'intro' }, el('h1', {}, p.title), facts(p)),
    el('section', { class: 'panel' }, statusLine(p), p.status !== 'OPEN' && ladder(p, reached),
      el('div', { class: 'row' }, voiceButton(p, voiced, route), voices(p))),
    el('section', { class: 'panel' }, el('p', { class: 'text' }, p.description)),
    ...(canDispute ? [el('section', { class: 'panel' }, el('h2', {}, 'Is it really fixed?'),
      el('p', {}, 'You reported this. If the problem is still there, say so and it goes to the next level.'),
      form([{ name: 'reason', label: 'What is still wrong?', tag: 'textarea', required: true, maxlength: 400 }], 'It is not fixed',
        async (values) => { await api('POST', `/problems/${id}/dispute`, values); await route(); }))] : []),
    ...(timeline.length ? [el('section', { class: 'panel' }, el('h2', {}, 'What has happened'),
      el('ol', { class: 'timeline' }, timeline.map((e) => el('li', {},
        el('strong', {}, e.to === 'CLOSED' ? 'Closed' : e.to === 'RESOLVED' ? `${e.authorityName} replied`
          : e.from === e.to ? `${e.authorityName} replied` : `Sent to ${e.authorityName}`),
        el('p', {}, e.note), el('p', { class: 'small soft' }, when(e.at))))))] : [])];
}

/** Checks for news every 10 seconds, and redraws only if something changed. */
function refreshWhenChanged(id, before) {
  const mine = visit;
  clearInterval(refreshTimer);
  refreshTimer = setInterval(async () => {
    if (document.hidden) return;
    try {
      const now = await Promise.all([api('GET', `/problems/${id}`), api('GET', `/problems/${id}/timeline`)]);
      if (mine === visit && JSON.stringify(now) !== before) route();
    } catch { /* try again next time */ }
  }, 10000);
}

function newPage() {
  if (!session.get()) { askToLogIn(); return []; }
  return [
    el('div', { class: 'intro' }, el('h1', {}, 'Report a problem'), el('p', {}, 'Say what is wrong, where, and since when. Stick to what you have seen yourself.')),
    el('div', { class: 'panel' }, form([
      { name: 'title', label: 'Title', required: true, minlength: 10, maxlength: 140 },
      { name: 'description', label: 'What is happening?', hint: 'At least 30 characters.', tag: 'textarea', required: true, minlength: 30, maxlength: 5000 },
      { name: 'category', label: 'Category', tag: 'select', options: Object.entries(CATEGORIES) },
      { name: 'locality', label: 'Place', hint: 'Your area or campus.', required: true, maxlength: 120 },
    ], 'Post problem', async (values) => {
      const created = await api('POST', '/problems', values);
      location.hash = `#/problem/${created.id}`;
    }))];
}

function loggedIn(result) {
  session.set(result);
  drawNav();
  const target = returnTo;
  returnTo = '#/';
  location.hash = target;
}

function loginPage() {
  const email = { name: 'email', label: 'Email', type: 'email', required: true, autocomplete: 'email' };
  return [
    el('div', { class: 'intro' }, el('h1', {}, 'Log in to add your voice'), el('p', {}, 'Anyone can read. Posting and voicing need an account.')),
    ...(config.demo ? [el('section', { class: 'panel' }, el('h2', {}, 'Just looking around?'),
      el('p', {}, 'Use the shared demo account. No sign-up needed.'),
      form([], 'Use the demo account', async () => loggedIn(
        await api('POST', '/auth/login', { email: 'demo@echo.local', password: 'demo-password' }))))] : []),
    el('section', { class: 'panel' }, el('h2', {}, 'Log in'),
      form([email, { name: 'password', label: 'Password', type: 'password', required: true, autocomplete: 'current-password' }],
        'Log in', async (values) => loggedIn(await api('POST', '/auth/login', values)))),
    el('section', { class: 'panel' }, el('h2', {}, 'Create an account'),
      config.demo && el('p', { class: 'soft' }, 'This is a demo site, so a made-up email is fine. Don\'t reuse a real password.'),
      form([{ name: 'displayName', label: 'Your name', hint: 'Shown on problems you report.', required: true, minlength: 2, maxlength: 80, autocomplete: 'name' },
        email, { name: 'password', label: 'Password', hint: 'At least 8 characters.', type: 'password', required: true, minlength: 8, maxlength: 72, autocomplete: 'new-password' }],
      'Create account', async (values) => loggedIn(await api('POST', '/auth/register', values))))];
}

async function inboxPage() {
  const mails = await api('GET', '/demo/inbox');
  return [
    el('div', { class: 'intro' }, el('h1', {}, 'Demo inbox'),
      el('p', {}, 'Echo really sends nothing here. These are the emails the authorities would get. Open the newest one and answer as the authority.')),
    ...(mails.length ? mails.map((mail, i) => {
      const [before, after] = mail.body.split(/https?:\/\/\S+\/respond\.html#[\w-]+/);
      const token = mail.body.match(/respond\.html#([\w-]+)/)?.[1];
      return el('details', { class: 'panel mail', open: i === 0 },
        el('summary', {}, mail.subject), el('p', { class: 'small soft' }, `To ${mail.to}, ${when(mail.createdAt)}`),
        el('p', { class: 'text' }, before, token && el('a', { href: `/respond.html#${token}` }, 'Reply to this problem'), after));
    }) : [el('p', {}, 'Nothing yet. Voice an open problem until it reaches the first authority. ', el('a', { href: '#/' }, 'See the problems'))])];
}

// ---------- routing ----------

async function route() {
  const mine = ++visit;
  clearInterval(refreshTimer);
  const [, page, id] = (location.hash || '#/').split('/');
  let content;
  try {
    content = await ({ '': feedPage, problem: () => problemPage(id), new: newPage, login: loginPage, inbox: inboxPage }[page] || feedPage)();
  } catch (error) {
    content = [el('h1', {}, error.status === 404 ? 'This problem does not exist' : 'This page could not load'),
      el('p', {}, error.message), el('p', {}, el('a', { href: '#/' }, 'All problems'))];
  }
  if (mine === visit) main.replaceChildren(...content);
}

window.addEventListener('hashchange', async () => { await route(); window.scrollTo(0, 0); main.focus({ preventScroll: true }); });
window.addEventListener('session-ended', drawNav);
try { config = await api('GET', '/config'); } catch { /* the page itself will show the error */ }
drawNav();
route();
