// English. Every claim here must be true of the app as it is today: check before adding one.
// Strings may hold simple HTML (<strong>, <em>, <a>). {placeholders} are filled from site.json.

import guides from './guides.en.js'

export default {
    lang: 'en',
    name: 'English',
    paths: { home: '/', terms: '/terms/', privacy: '/privacy/',
        pos: '/pos-for-small-shops-kenya/', deni: '/deni-book/', stock: '/stock-management/', cash: '/balance-cash-and-mpesa/' },
    guides,

    meta: {
        title: 'Duka app for sales, stock and deni in Kenya | DigiDuka',
        description: 'Duka Close by DigiDuka: record sales, M-Pesa, deni, stock and expenses on your phone, and know every night if the cash is right. Free for {trialDays} days.',
    },

    nav: { features: 'What it does', how: 'How it works', pricing: 'Pricing', contact: 'Contact', login: 'Log in', skip: 'Skip to content', menu: 'Menu' },

    hero: {
        eyebrow: 'Duka Close, by DigiDuka',
        title: 'Know exactly what your shop made today.',
        lead: 'Duka Close is the evening book for Kenyan shops: a simple POS and stock app on your phone. Record sales, M-Pesa, deni and expenses as they happen, count the drawer at night, and see at once whether the cash is right.',
        primary: 'Start a free {trialDays}-day trial',
        secondary: 'Call {phoneDisplay}',
        note: 'We set it up with you. No card, no payment details.',
        points: ['Cash, Pochi, Till and deni', 'Works on any smartphone', 'Cashiers never see your profit'],
    },

    // The pictures of the app are real screens, taken from a demo shop.
    visual: {
        phoneAlt: 'The Close day screen in Duka Close: KSh 3,673 expected in the drawer, KSh 3,623 counted, short by KSh 50.',
        sales: ['Sales today', 'KSh 7,004', '18 sales'],
        short: ['The drawer', 'Short by KSh 50', 'A note is needed before the day can close'],
        appNote: 'Real screens from Duka Close, with a demo shop.',
    },

    story: {
        eyebrow: 'Made for the duka',
        title: 'Built around how a Kenyan shop really runs.',
        lead: 'Cash and M-Pesa side by side. Customers who pay at the end of the month. A drawer that has to be counted every night, often by someone else. Duka Close is made for the duka, the kiosk and the mini-mart, and for the owner who cannot be there all day.',
        photoAlt: 'A shopkeeper hangs packets of snacks inside the wire mesh of her shop.',
        photo2Alt: 'A shopkeeper pours cooking oil for a customer at the counter of his shop.',
    },

    problem: {
        title: 'The end of the day should not be a guess.',
        items: [
            ['The cash never quite matches', 'Something is short, and by morning nobody remembers why.'],
            ['Deni lives in an exercise book', 'Pages get lost, due dates pass, and customers forget what they owe.'],
            ['Profit shows up too late', 'You find out the shop lost money only at the end of the month, if at all.'],
        ],
    },

    features: {
        title: 'Everything the evening book needs. Nothing it does not.',
        // Each of these is shown beside a real screen from the app
        showcase: [
            ['Every sale, however it is paid', 'Cash, Pochi la Biashara, Till or deni, or one sale split across several. A sale entered by mistake is reversed with a reason, never deleted.'],
            ['Deni that is not forgotten', 'Customers are kept by phone number, each deni with its due date. Repayments come off the oldest first, and you see who is overdue and for how long.'],
            ['Profit you can see', 'Today, this week and this month: sales, what the goods cost, expenses and estimated profit, compared with the period before. Only the owner sees these figures.'],
            ['More than one shop', 'Each shop opens and closes its own day. You see every shop together, or one at a time.'],
        ],
        more: 'And in every plan',
        grid: [
            ['A drawer count that tells the truth', 'Duka Close works out what should be in the drawer. Your cashier counts what is there. Any difference shows straight away, and a short or over drawer needs a note before the day can close.'],
            ['Stock that keeps itself', 'Deliveries, sales, refunds and damaged goods update the stock as they happen. A low-stock list tells you what to buy. Bring your items in from a spreadsheet.'],
            ['Cashiers you can trust', 'Cashiers record sales but never see your costs or profit. Everything has a name and a time on it, in a history you can search.'],
            ['On the phone you already have', 'It runs in the phone’s browser: nothing to install. Everyone logs in with their phone number.'],
        ],
        shots: {
            sell: 'Making a sale in Duka Close: five items picked, KSh 890 in total.',
            pay: 'Paying for that sale: KSh 300 in cash and KSh 590 by Pochi la Biashara.',
            deni: 'The deni list: three customers who owe KSh 1,891 between them, each with a due date.',
            overview: 'The owner’s overview: today’s sales across both shops.',
            closes: 'The owner’s closes board: one shop still open, one closed KSh 50 short with the cashier’s note.',
        },
    },

    how: {
        title: 'How a day works',
        steps: [
            ['Morning', 'Open the day with the cash in the drawer. Last night’s count is already suggested.'],
            ['During the day', 'Record each sale, deni repayment and expense as it happens. It takes seconds.'],
            ['Evening', 'Count the drawer and close the day. The close is saved as it was, and cannot be changed afterwards.'],
        ],
        setupTitle: 'We set you up',
        setup: 'Call or WhatsApp us. We create your shop with you, load your items and add your cashiers, so you start recording on day one.',
    },

    pricing: {
        title: 'Pricing',
        lead: 'Every plan includes everything above. Plans differ only in how many shops you run. Start with {trialDays} days free; after that, pay monthly by M-Pesa.',
        plans: [
            ['Starter', 'One shop'],
            ['Growth', 'Up to three shops'],
            ['Business', 'As many shops as you need'],
        ],
        includes: ['All features', 'Unlimited cashiers', 'Unlimited items and sales'],
        price: 'Call for the price',
        cta: 'Ask the price on WhatsApp',
        start: 'Start free',
        trial: '{trialDays} days free',
    },

    faq: {
        title: 'Questions shops ask',
        items: [
            ['Do I need a computer?', 'No. Duka Close works in the browser of any smartphone, tablet or computer.'],
            ['Does it work without internet?', 'No. Duka Close needs a data connection to record a sale. It uses little data.'],
            ['Can my cashier see how much I make?', 'No. Cashiers record sales, deni and expenses and count the drawer. Costs, profit and the reports are for the owner only.'],
            ['Who can see my shop’s records?', 'Only the people you add. Each business’s records are kept apart from every other business’s.'],
            ['What happens when the trial ends?', 'Tell us which plan you want and pay by M-Pesa. If a payment is late, you get {graceDays} days’ grace with a reminder. After that your records stay readable, and you can still close an open day, until you pay.'],
            ['Can I stop?', 'Yes. You pay month by month, and there is no contract to break.'],
        ],
    },

    contact: {
        title: 'Talk to us',
        lead: 'We answer calls and WhatsApp messages and set up new shops ourselves.',
        whatsapp: 'WhatsApp',
        call: 'Call',
        email: 'Email',
        where: 'Where',
        whatsappText: 'Hello, I would like to try Duka Close for my shop.',
        priceText: 'Hello, I would like to know the price of Duka Close.',
        photoAlt: 'An M-Pesa and Equity agent shop in Nairobi.',
    },

    footer: {
        tagline: 'The evening book for your shop.',
        terms: 'Terms of service',
        privacy: 'Privacy policy',
        login: 'Log in to Duka Close',
        rights: 'All rights reserved.',
        photos: 'Photos',
        cropped: 'cropped',
    },

    notFound: { title: 'Page not found', lead: 'That page does not exist.', back: 'Go to the home page' },

    legal: {
        updated: 'Last updated',
        draft: 'This is a plain-language document. If anything in it is unclear, ask us.',
        langNote: '',
    },

    // ------------------------------------------------------------------ terms of service

    terms: {
        title: 'Terms of service',
        sections: [
            ['Who we are', [
                'These terms are an agreement between you and {legalName} (“DigiDuka”, “we”), of {town}, {country}, about your use of Duka Close, the shop record-keeping service at {appUrl}.',
                'By creating an account or using Duka Close you agree to these terms. If you use it for a business, you agree on behalf of that business.',
            ]],
            ['The service', [
                'Duka Close lets a shop record its sales, payments, deni (customer credit), expenses, stock and cash counts, close each business day, and see reports about them.',
                'The figures Duka Close shows are worked out from what you and your staff record. They are a tool for running your shop, not accounting, tax or legal advice. You are responsible for checking them and for keeping any records the law requires of your business.',
            ]],
            ['Your account and your people', [
                'The owner of an account decides who works in it. You are responsible for everyone you add, such as your cashiers, and for what they record.',
                'Keep passwords private. Tell us at once if you think someone else has used your account. We may lock an account to protect it.',
                'You must give us true details, including a phone number that belongs to you.',
            ]],
            ['Trial, plans and payment', [
                'A new business may use Duka Close free for {trialDays} days. After that, the service is paid for monthly, in advance, according to the plan you choose. Plans differ in how many shops they allow.',
                'Prices are agreed with you before you pay. We may change prices with at least 30 days’ notice, and the change applies from your next payment after that notice.',
                'You pay by M-Pesa as we tell you. Payments are not refundable, except where the law requires it.',
                'If a payment is late, you have {graceDays} days of grace with full use. After that the account becomes read-only: you can see your records and close a day that is open, but not record anything new. If payment is still not made, we may suspend the account.',
            ]],
            ['Your records', [
                'The records you put into Duka Close belong to you. We use them only to provide the service to you, as our privacy policy explains.',
                'You must have the right to record what you record. This includes your customers’ names and phone numbers for deni: tell your customers you keep these, and use them only for your shop.',
            ]],
            ['Fair use', [
                'Do not use Duka Close to break the law, to record anything you have no right to, to try to reach another business’s records, to test or overload our systems without our permission, or to resell the service.',
                'We may suspend an account that breaks these rules or puts the service or other users at risk. Where we reasonably can, we will warn you first.',
            ]],
            ['Availability and changes', [
                'We work to keep Duka Close running and your records safe, but we cannot promise it will always be available or free of errors. It needs an internet connection to work.',
                'We improve the service over time and may change or remove features. If a change takes away something important to you, tell us.',
            ]],
            ['Responsibility', [
                'Duka Close is provided as it is. As far as the law allows, we are not responsible for indirect losses, such as lost profit or lost business, and our total responsibility to you for any claim is limited to what you paid us in the three months before it arose.',
                'Nothing in these terms limits a right you have under Kenyan law that cannot be limited, including under the Consumer Protection Act.',
            ]],
            ['Ending the agreement', [
                'You may stop at any time by telling us. The service then runs until the end of the month you have paid for.',
                'We may end the agreement with 30 days’ notice, or at once if you seriously break these terms.',
                'When an account ends, we keep its records for {deleteAfterCancelDays} days, so you can change your mind or ask us for a copy, and then delete them, except anything the law requires us to keep longer.',
            ]],
            ['Changes to these terms', [
                'We may update these terms. If a change matters, we will tell account owners at least 30 days before it applies. Using Duka Close after that means you accept the new terms.',
            ]],
            ['Law and disputes', [
                'These terms are governed by the laws of Kenya. If we disagree, we will first try to settle it by talking. If that fails, the courts of Kenya decide.',
            ]],
            ['Contact', [
                'Call or WhatsApp {phoneDisplay}, or email {email}.',
            ]],
        ],
    },

    // ------------------------------------------------------------------ privacy policy

    privacy: {
        title: 'Privacy policy',
        sections: [
            ['Who we are', [
                '{legalName} (“DigiDuka”, “we”), of {town}, {country}, runs Duka Close. This policy explains what personal data we handle, why, and your rights under Kenya’s Data Protection Act, 2019.',
                'For the details of people who use Duka Close (owners and cashiers) and for our clients’ billing details, we are the <strong>data controller</strong>. For the records a shop keeps about its own customers, such as deni customers’ names and phone numbers, <strong>the shop is the data controller</strong> and we process them on the shop’s behalf, only to provide the service.',
            ]],
            ['What we collect', [
                { ul: [
                    '<strong>People who use Duka Close:</strong> name, phone number, a password stored only in scrambled (hashed) form, and which shops each person works in.',
                    '<strong>The shop’s records:</strong> items, prices, costs and stock; sales and how they were paid; expenses and money movements with any notes; deni, repayments and write-offs; cash counts and day closes. Each record notes who made it and when.',
                    '<strong>The shop’s customers:</strong> for deni, the customer’s name and phone number, what they owe and when it is due.',
                    '<strong>Billing:</strong> your business name, plan, and the payments you make, including M-Pesa transaction codes.',
                    '<strong>Security records:</strong> the internet (IP) address used to log in or make a request, and failed login attempts, kept to protect accounts from break-ins.',
                ] },
                'We do not collect M-Pesa PINs, card numbers or national ID numbers, and we do not need them.',
            ]],
            ['Why we use it', [
                { ul: [
                    'To provide Duka Close to you under our agreement: to log you in, keep your records and show you your reports.',
                    'To keep accounts and records secure, and to find and fix problems.',
                    'To bill you and to contact you about your account.',
                    'To meet our legal obligations.',
                ] },
                'We do not sell personal data, we do not use it for advertising, and we do not use a shop’s records for anything except providing the service to that shop.',
            ]],
            ['Cookies and this website', [
                'This website ({siteUrl}) sets no cookies and uses no tracking or analytics. The Duka Close app uses two cookies, both needed for it to work: one keeps you logged in, and one protects your account against forged requests. It uses no others.',
            ]],
            ['Who else handles it', [
                'Our servers are rented from a hosting provider, which stores the data for us and may not use it for anything else. We may also share data where the law requires it, for example with a court or regulator.',
                'When a new shop signs up, we send ourselves an email with the shop’s name, its plan, and the owner’s name and phone number, so that we can call them. Resend, the company that sends our emails, delivers that message, and Zoho, the company that hosts our mailbox, stores it.',
                'Each business’s records are kept separate. People in one business cannot see another business’s records.',
            ]],
            ['Data kept outside Kenya', [
                'Our servers are located outside Kenya, so the data you record in Duka Close is stored outside Kenya. We do this under the safeguards the Data Protection Act requires, including a provider bound to protect the data and to use it only on our instructions.',
            ]],
            ['How long we keep it', [
                { ul: [
                    'Your account and the shop’s records: for as long as you use Duka Close. When an account ends, for {deleteAfterCancelDays} days, and then they are deleted.',
                    'Internet (IP) addresses in our server logs: {accessLogDays} days.',
                    'Billing records: as long as tax law requires.',
                ] },
            ]],
            ['How we protect it', [
                'Connections are encrypted (HTTPS). Passwords are stored only in hashed form. Repeated failed logins lock an account for a while. Sales, closes and other records are never silently changed: a correction is a new record with a reason, so the history stays true.',
            ]],
            ['Your rights', [
                'You have the right to be told how your data is used, to see the data we hold about you, to have it corrected or deleted, to object to its use, and to receive a copy of it. To use these rights, contact us using the details below. We will answer within the time the law sets.',
                'If you are a shop’s customer, please ask the shop first: it decides what it records about you. We will help the shop answer you.',
                'If you are not satisfied with our answer, you may complain to the Office of the Data Protection Commissioner (ODPC), www.odpc.go.ke.',
            ]],
            ['Children', [
                'Duka Close is for businesses and is not meant for anyone under 18.',
            ]],
            ['Changes', [
                'We will update this policy when what we do changes, and tell account owners about important changes before they apply.',
            ]],
            ['Contact', [
                'Call or WhatsApp {phoneDisplay}, or email {email}.',
            ]],
        ],
    },
}
