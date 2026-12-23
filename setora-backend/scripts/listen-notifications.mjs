// Logs in and prints every live notification pushed to that user over WebSocket (STOMP), until Ctrl+C.
// Handy to check pushes without the frontend: run it, then book / cancel / review from another terminal
// (e.g. http/notification-recipients.http).
//
// Usage (Node 22+, backend running):
//   node scripts/listen-notifications.mjs
//
// Optional environment variables:
//   API_URL   default http://localhost:8080
//   EMAIL     default owner100@setora.test   (owner of business 100, notified about its bookings)
//   PASSWORD  default #nr1Password

const API_URL = process.env.API_URL ?? 'http://localhost:8080';
const EMAIL = process.env.EMAIL ?? 'owner100@setora.test';
const PASSWORD = process.env.PASSWORD ?? '#nr1Password';

const NUL = '\0';

// a STOMP frame: command, headers, empty line, body, NUL
function frame(command, headers = {}, body = '') {
    const lines = Object.entries(headers).map(([key, value]) => `${key}:${value}`);
    return [command, ...lines, '', body].join('\n') + NUL;
}

function parse(raw) {
    const [head, ...rest] = raw.split('\n\n');
    const [command, ...headerLines] = head.split('\n');
    const headers = Object.fromEntries(headerLines.map((line) => line.split(/:(.*)/s).slice(0, 2)));
    return { command, headers, body: rest.join('\n\n') };
}

async function login() {
    const response = await fetch(`${API_URL}/api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: EMAIL, password: PASSWORD }),
    });
    if (!response.ok) throw new Error(`Login failed: ${response.status} ${await response.text()}`);
    return (await response.json()).accessToken;
}

const accessToken = await login();
const socket = new WebSocket(API_URL.replace(/^http/, 'ws') + '/ws');
let buffer = '';

socket.addEventListener('open', () => {
    socket.send(frame('CONNECT', {
        'accept-version': '1.2',
        host: new URL(API_URL).hostname,
        'heart-beat': '0,0',
        Authorization: `Bearer ${accessToken}`,
    }));
});

socket.addEventListener('message', (event) => {
    buffer += event.data;
    let end;
    while ((end = buffer.indexOf(NUL)) >= 0) {
        const raw = buffer.slice(0, end).replace(/^\n+/, '');
        buffer = buffer.slice(end + 1);
        if (!raw) continue;

        const { command, headers, body } = parse(raw);
        if (command === 'CONNECTED') {
            socket.send(frame('SUBSCRIBE', { id: '0', destination: '/user/queue/notifications' }));
            console.log(`Connected as ${EMAIL}, waiting for notifications (Ctrl+C to stop)...`);
        } else if (command === 'MESSAGE') {
            const notification = JSON.parse(body);
            console.log(`\n[${notification.createdAt}] ${notification.kind}: ${notification.title}`);
            console.log('  ' + notification.body.replaceAll('\n', '\n  '));
        } else if (command === 'ERROR') {
            console.error(`STOMP error: ${headers.message ?? ''} ${body}`);
        }
    }
});

socket.addEventListener('close', (event) => {
    console.log(`Connection closed (${event.code})`);
    process.exit(event.code === 1000 ? 0 : 1);
});
socket.addEventListener('error', (event) => console.error('WebSocket error', event.message ?? ''));
