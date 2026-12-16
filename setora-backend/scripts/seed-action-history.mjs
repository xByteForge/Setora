// Fills the action history of one user by calling the endpoints that record history entries.
//
// Usage (Node 18+, backend running):
//   node scripts/seed-action-history.mjs
//
// Optional environment variables:
//   API_URL      default http://localhost:8080
//   EMAIL        default client1@setora.test   (log in with this user in the frontend to see the entries)
//   PASSWORD     default #nr1Password
//   BUSINESS_ID  business used for bookings and reviews; default: first seeded business with services (100 -> 87)
//
// Entries recorded, in order:
//   APPOINTMENT_CREATED, APPOINTMENT_UPDATED, APPOINTMENT_CREATED, APPOINTMENT_CANCELLED,
//   REVIEW_CREATED + REVIEW_DELETED,
//   BUSINESS_CREATED

const API_URL = process.env.API_URL ?? 'http://localhost:8080';
const EMAIL = process.env.EMAIL ?? 'client1@setora.test';
const PASSWORD = process.env.PASSWORD ?? '#nr1Password';
const BUSINESS_ID = process.env.BUSINESS_ID ? Number(process.env.BUSINESS_ID) : null;

const DETAILED_BUSINESS_IDS = Array.from({ length: 14 }, (_, i) => 100 - i);
const DAYS_TO_SEARCH = 21;

let accessToken = null;

async function request(method, path, { body, form, expected = [200] } = {}) {
    const headers = {};
    if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
    if (body !== undefined) headers['Content-Type'] = 'application/json';

    const response = await fetch(API_URL + path, {
        method,
        headers,
        body: form ?? (body !== undefined ? JSON.stringify(body) : undefined),
    });

    const text = await response.text();
    const data = text ? safeJson(text) : null;

    if (!expected.includes(response.status)) {
        const error = new Error(`${method} ${path} -> ${response.status}: ${text}`);
        error.status = response.status;
        throw error;
    }
    return data;
}

function safeJson(text) {
    try {
        return JSON.parse(text);
    } catch {
        return text;
    }
}

function isoDate(daysFromToday) {
    return new Date(Date.now() + daysFromToday * 86_400_000).toISOString().slice(0, 10);
}

function step(type, message) {
    console.log(`  [${type}] ${message}`);
}

async function login() {
    const auth = await request('POST', '/api/auth/login', { body: { email: EMAIL, password: PASSWORD } });
    accessToken = auth.accessToken;
    return auth.user.id;
}

async function loadBusiness(businessId) {
    const [services, employees] = await Promise.all([
        request('GET', `/api/businesses/${businessId}/services`),
        request('GET', `/api/businesses/${businessId}/employees`),
    ]);
    const activeServices = services.filter((s) => s.active);
    const pairs = employees
        .filter((e) => e.active)
        .flatMap((e) =>
            activeServices.filter((s) => e.serviceIds.includes(s.id)).map((s) => ({ employee: e, service: s })));
    return { businessId, pairs };
}

async function pickBusiness() {
    const candidates = BUSINESS_ID ? [BUSINESS_ID] : DETAILED_BUSINESS_IDS;
    for (const id of candidates) {
        try {
            const business = await loadBusiness(id);
            if (business.pairs.length > 0) return business;
        } catch (e) {
            if (e.status !== 404) throw e;
        }
    }
    throw new Error(`No business with active services and employees found (tried ${candidates.join(', ')})`);
}

// books the first free slot found in the next DAYS_TO_SEARCH days
async function bookFirstFreeSlot(business, clientId, note) {
    for (let day = 1; day <= DAYS_TO_SEARCH; day++) {
        const date = isoDate(day);
        for (const { employee, service } of business.pairs) {
            const times = await request(
                'GET',
                `/api/businesses/${business.businessId}/availability?date=${date}&serviceId=${service.id}&employeeId=${employee.id}`);
            if (!times?.length) continue;

            return request('POST', '/api/appointments', {
                expected: [201],
                body: {
                    businessId: business.businessId,
                    serviceId: service.id,
                    employeeId: employee.id,
                    clientId,
                    date,
                    startTime: times[0],
                    paymentMethod: 'PHYSICAL',
                    clientNote: note,
                },
            });
        }
    }
    throw new Error(`No free slot in the next ${DAYS_TO_SEARCH} days at business ${business.businessId}`);
}

async function findUnreviewedBooking(preferredBusinessId) {
    const ids = [preferredBusinessId, ...DETAILED_BUSINESS_IDS.filter((id) => id !== preferredBusinessId)];
    for (const businessId of ids) {
        try {
            const bookings = await request('GET', `/api/reviews/${businessId}/unreviewed-bookings`);
            if (bookings?.length) return { businessId, appointmentId: bookings[0].id };
        } catch (e) {
            if (e.status !== 404) throw e;
        }
    }
    return null;
}

async function createBusiness() {
    const suffix = Date.now().toString(36);
    const categories = await request('GET', '/api/businesses/categories');

    const data = {
        name: `Test Business ${suffix}`,
        slug: `test-business-${suffix}`,
        description: 'Created by seed-action-history script',
        categoryId: categories[0].id,
        email: `test-business-${suffix}@setora.test`,
        timezone: 'Europe/Bucharest',
        location: { locationName: 'Test location', address: 'Strada Test 1, Cluj-Napoca', latitude: 46.77, longitude: 23.59 },
        tags: ['test'],
    };

    const form = new FormData();
    form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));

    return request('POST', '/api/businesses', { form, expected: [201] });
}

async function main() {
    console.log(`API: ${API_URL}, user: ${EMAIL}`);

    const userId = await login();
    console.log(`Logged in, user id ${userId}`);

    const business = await pickBusiness();
    console.log(`Using business ${business.businessId}\n`);

    const updated = await bookFirstFreeSlot(business, userId, 'Booked by seed script');
    step('APPOINTMENT_CREATED', `appointment ${updated.id}`);

    await request('PATCH', `/api/appointments/${updated.id}`, { body: { clientNote: 'Note changed by seed script' } });
    step('APPOINTMENT_UPDATED', `appointment ${updated.id}`);

    const cancelled = await bookFirstFreeSlot(business, userId, 'Booked by seed script, will be cancelled');
    step('APPOINTMENT_CREATED', `appointment ${cancelled.id}`);

    await request('PATCH', `/api/appointments/${cancelled.id}/cancel`);
    step('APPOINTMENT_CANCELLED', `appointment ${cancelled.id}`);

    const unreviewed = await findUnreviewedBooking(business.businessId);
    if (unreviewed) {
        const review = await request('POST', '/api/reviews', {
            expected: [201],
            body: { ...unreviewed, rating: 5, content: 'Review from seed script' },
        });
        step('REVIEW_CREATED', `review ${review.id} for appointment ${unreviewed.appointmentId}`);

        await request('DELETE', `/api/reviews/${review.id}`, { expected: [204] });
        step('REVIEW_DELETED', `review ${review.id}`);
    } else {
        step('skipped', 'REVIEW_CREATED / REVIEW_DELETED: no past confirmed appointment without a review for this user');
    }

    const createdBusiness = await createBusiness();
    step('BUSINESS_CREATED', `business ${createdBusiness.id} (${createdBusiness.slug ?? ''})`);

    const history = await request('GET', '/api/action-history?page=0&size=10');
    console.log(`\nLatest action history (${history.page?.totalElements ?? '?'} entries in total):`);
    for (const entry of history.content ?? []) {
        console.log(`  ${entry.occurredAt}  ${entry.type.padEnd(22)} ${entry.title}`);
    }
}

main().catch((e) => {
    console.error(`\nFailed: ${e.message}`);
    process.exit(1);
});
