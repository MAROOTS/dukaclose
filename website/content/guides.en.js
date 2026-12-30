// The guide pages in English: one page per thing a shop owner looks for. Same rules as en.js:
// every claim about the app must be true today, and content/guides.sw.js must have the same shape.
// Each page must be worth reading by someone who never signs up.

export default {
    eyebrow: 'Guide',
    title: 'Guides for running a shop',
    lead: 'Plain help with the parts of a duka that go wrong most often.',
    read: 'Read the guide',
    home: 'Home',
    questions: 'Common questions',
    more: 'More guides',
    ctaTitle: 'Try it in your own shop',
    ctaText: 'Duka Close is free for {trialDays} days. We set it up with you, and there is no card to enter.',

    items: {
        pos: {
            nav: 'POS for small shops',
            card: 'What a duka really needs from a POS, and what it can do without.',
            metaTitle: 'POS system for small shops in Kenya | Duka Close',
            description: 'What a duka, kiosk or mini-mart in Kenya needs from a POS system: cash, M-Pesa and deni in one place, stock, cashiers and a daily close, all on a phone.',
            title: 'A POS system for small shops in Kenya',
            lead: 'A small shop does not need a till computer, a scanner and a yearly licence. It needs to know what was sold, how it was paid for, and whether the cash is right tonight.',
            shotAlt: 'Making a sale in Duka Close on a phone: five items picked, KSh 890 in total.',
            sections: [
                ['What a POS does for a duka', [
                    'POS means “point of sale”: the place where you record what a customer buys and how they pay. In a supermarket that is a computer with a scanner and a cash drawer. In a duka, the same job can be done on the phone in your pocket.',
                    'The recording is only half of it. The useful part comes afterwards: what sold today, what is running out, who still owes you, and whether the money in the drawer matches the sales.',
                ]],
                ['What to look for before you choose one', [
                    { ul: [
                        '<strong>All the ways your customers pay.</strong> Cash, Pochi la Biashara, Till and deni, and one sale split between them, because that is how people really pay.',
                        '<strong>Deni with a name and a due date.</strong> A POS that only knows “paid” sends you back to the exercise book.',
                        '<strong>A daily close.</strong> It should tell you how much cash ought to be in the drawer, so a shortage shows the same night.',
                        '<strong>Separate logins.</strong> Your cashier should be able to sell without seeing your costs and profit.',
                        '<strong>A history nobody can quietly change.</strong> A mistake should be corrected with a reason, not deleted.',
                        '<strong>No special equipment.</strong> If it needs a new machine, count that in the price.',
                    ] },
                ]],
                ['How Duka Close does it', [
                    'Duka Close runs in the browser of any smartphone, tablet or computer, so there is nothing to install. You pick the items, choose how the customer pays, and the stock goes down by itself. Receipts can be shared from the phone or printed from the browser.',
                    'In the evening the cashier counts the drawer and Duka Close shows the difference. As the owner you also see sales, expenses and estimated profit, for one shop or for all of them together.',
                ]],
                ['What it does not do', [
                    'It is fair to know this before you start. Duka Close needs a data connection to record a sale. It has no barcode scanning. It is not connected to your M-Pesa line: your cashier chooses “Pochi” or “Till” and checks the payment message as usual. And it is a record-keeping tool, not a tax invoicing system.',
                ]],
            ],
            faq: [
                ['Can I use my phone as a POS?', 'Yes. Duka Close works in the phone’s browser. Everyone who sells logs in with their own phone number.'],
                ['How much does it cost?', 'It is free for {trialDays} days, then paid monthly by M-Pesa. The price depends on how many shops you run: call or WhatsApp {phoneDisplay}.'],
                ['How long does it take to set up?', 'We do it with you. You can type a few items in and start selling the same day, or bring a full list from a spreadsheet.'],
            ],
        },

        deni: {
            nav: 'Keeping a deni book',
            card: 'How to give credit without losing track of it, or of the customer.',
            metaTitle: 'Deni book app for shops in Kenya | Duka Close',
            description: 'How to manage deni in your shop: what to write down, how to set limits and due dates, and how to follow up politely. With a deni book on your phone.',
            title: 'A deni book that does not get lost',
            lead: 'Deni keeps good customers coming back. It also ties up the money you need for stock. The difference is in how carefully it is written down and followed up.',
            shotAlt: 'The deni list in Duka Close: three customers who owe KSh 1,891 between them, each with a due date.',
            sections: [
                ['What to write down every time', [
                    'A lot of deni is lost through poor records, not bad customers. For each one, write down:',
                    { ul: [
                        '<strong>Who:</strong> the name and the phone number. There may be three Marys, but only one with that number.',
                        '<strong>How much,</strong> and what they took.',
                        '<strong>When they will pay.</strong> A deni without a date is hard to ask for.',
                        '<strong>Who gave it,</strong> if someone else works in your shop.',
                    ] },
                ]],
                ['Four rules that keep deni under control', [
                    { ol: [
                        '<strong>Decide the limit before they ask.</strong> A customer who always pays KSh 500 on time may not manage KSh 5,000.',
                        '<strong>Agree the date at the counter.</strong> It is much easier than bringing it up later.',
                        '<strong>Put every payment against the oldest deni first,</strong> so old balances do not hide behind new ones.',
                        '<strong>Look at the list once a week.</strong> A reminder after three days is friendly. After three months it is a quarrel.',
                    ] },
                ]],
                ['How to ask without losing the customer', [
                    'Keep it short, exact and private: “Habari Mary, your balance is KSh 650 from 3rd June. Can you pay by Friday?” An exact amount and date leaves nothing to argue about. If they cannot pay everything, accept a part and write it down in front of them.',
                ]],
                ['How Duka Close keeps your deni', [
                    'Each customer is kept by phone number, and each deni has its due date. You can set a credit limit for a customer. A repayment comes off the oldest deni first, and you see who is overdue and by how long.',
                    'Deni paid in cash is added to what should be in the drawer that evening, so your daily count stays right. If a deni will never be paid, you can write it off with a reason, and it stays in the history.',
                ]],
            ],
            faq: [
                ['Does Duka Close send reminders to my customers?', 'It writes them for you. Open the customer, and the reminder is ready in Swahili or English with the balance and the due date. One tap opens it in WhatsApp. You send it yourself: nothing goes out on its own.'],
                ['Can one sale be part cash and part deni?', 'Yes. One sale can be split between cash, Pochi, Till and deni.'],
                ['Is it all right to keep customers’ phone numbers?', 'Tell your customers that you keep them, and use them only for your shop. Kenya’s Data Protection Act applies to a shop’s records too.'],
            ],
        },

        stock: {
            nav: 'Managing your stock',
            card: 'Know what to buy, what is missing, and what each item really earns.',
            metaTitle: 'Stock management for small shops in Kenya | Duka Close',
            description: 'A simple way to manage stock in a duka or mini-mart: count once, record deliveries, know when to reorder, and find out where goods go missing.',
            title: 'Stock management for a small shop',
            lead: 'Empty shelves lose sales, and full shelves of the wrong thing hold your money. You do not need a complicated system: count once, then record what comes in and what goes out.',
            shotAlt: 'The owner’s overview in Duka Close: today’s sales across two shops.',
            sections: [
                ['Start with one honest count', [
                    'Choose a quiet hour and count what is on the shelf and in the store. Begin with the twenty items that sell most. They are most of your money, and you can add the rest during the week.',
                    'Write what each unit <strong>cost</strong> you as well as the price you sell at. Without the cost, you can see sales but never profit.',
                ]],
                ['Buy by the sack, sell by the kilo', [
                    'This is where many stock books go wrong. If a 50 kg sack of sugar costs KSh 6,000, one kilo costs you KSh 120. Sold at KSh 150, it earns KSh 30 a kilo, or KSh 1,500 for the sack if nothing is spilled or lost.',
                    'Keep the stock in the unit you <strong>sell</strong>, and turn each delivery into that unit when it arrives.',
                ]],
                ['Know when to reorder', [
                    'For each fast item, ask how many you sell in a day and how many days a delivery takes. If you sell 8 loaves a day and need two days to get more, order when you reach 16, plus a few extra for a busy day.',
                ]],
                ['When the shelf and the book do not agree', [
                    { ul: [
                        '<strong>Damaged or expired goods</strong> that were thrown away and never written down.',
                        '<strong>Goods taken home</strong> without being recorded.',
                        '<strong>Sales nobody entered,</strong> usually at the busiest hour.',
                        '<strong>Short deliveries</strong> that nobody counted at the door.',
                        '<strong>Theft.</strong> It is only possible to tell once the other four are being recorded.',
                    ] },
                    'Count a few items every week instead of everything once a year. You will find the reason while people still remember.',
                ]],
                ['How Duka Close helps', [
                    'Every sale takes the item off your stock and every delivery adds to it. You sell by the piece, kilo or litre, and can receive by the sack or carton. You set a reorder level for each item, and the low-stock list tells you what to buy. Damaged, expired and lost goods are recorded with a reason.',
                    'It works out the average cost of each item from what you paid, so estimated profit is there for the owner to see, and hidden from cashiers. Items can be brought in from a spreadsheet, and each shop has its own stock.',
                ]],
            ],
            faq: [
                ['Can I import my stock from Excel?', 'Yes. Save your list as a CSV file and import it. Duka Close checks the file first and tells you what to fix before anything is saved.'],
                ['Does it scan barcodes?', 'No. You find an item by typing part of its name.'],
                ['Can I manage stock for more than one shop?', 'Yes. Each shop has its own stock, prices and reorder levels, and the owner sees them all.'],
            ],
        },

        cash: {
            nav: 'Balancing cash and M-Pesa',
            card: 'The evening sum, step by step, and what to check when it is short.',
            metaTitle: 'How to balance cash and M-Pesa in your shop | Duka Close',
            description: 'How to close your shop’s day: work out the cash that should be in the drawer, keep M-Pesa separate, and find out why the money is short. With an example.',
            title: 'How to balance cash and M-Pesa at the end of the day',
            lead: 'It takes ten minutes, and it is the best habit a shop can have. Here is the sum, with an example you can copy into a notebook tonight.',
            shotAlt: 'The Close day screen in Duka Close: KSh 3,673 expected in the drawer, KSh 3,623 counted, short by KSh 50.',
            sections: [
                ['Keep the drawer and the phone apart', [
                    'Cash is checked by counting the drawer. M-Pesa is checked against your Pochi or Till messages. If you add them together, a mistake in one hides in the other. So do two separate checks.',
                ]],
                ['The sum for the drawer', [
                    { ol: [
                        'Start with the <strong>opening float</strong>: the cash that was in the drawer this morning.',
                        'Add <strong>cash sales</strong>.',
                        'Add <strong>deni paid in cash</strong> today, and any other cash you put in.',
                        'Take away <strong>cash paid out</strong>: suppliers, transport, wages, or money you took for yourself.',
                        'Take away <strong>cash refunds</strong>.',
                    ] },
                    'What is left is the cash that <strong>should</strong> be there. Now count the drawer. Count before you look at the answer, so the number you want does not lead you.',
                ]],
                ['An example', [
                    { ul: [
                        'Opening float: KSh 2,000',
                        'Cash sales: + KSh 14,500',
                        'Deni paid in cash: + KSh 1,200',
                        'Bread supplier paid in cash: − KSh 3,000',
                        'Transport: − KSh 200',
                        '<strong>Should be in the drawer: KSh 14,500</strong>',
                        'Counted: KSh 14,450',
                        '<strong>Short by KSh 50</strong>',
                    ] },
                ]],
                ['The check for M-Pesa', [
                    'Add up the sales and deni payments you recorded as Pochi or Till, then compare the total with the money received on that line today. Look for payments sent to the wrong number, payments made to your personal line, and sales written as cash that were really M-Pesa.',
                ]],
                ['If it does not balance', [
                    { ul: [
                        '<strong>Count again,</strong> and let someone else do it.',
                        '<strong>Look for a sale recorded the wrong way.</strong> If cash is short and M-Pesa is over by the same amount, that is almost always the reason.',
                        '<strong>Ask about small payments out:</strong> water, a boda, change given to a neighbour.',
                        '<strong>Check the change given</strong> on big notes.',
                        '<strong>Write down the difference</strong> even when you cannot explain it. One short day is a mistake. The same shortage every Tuesday is a pattern.',
                    ] },
                ]],
                ['Let the app do the sum', [
                    'Duka Close works out the expected cash from the day’s records. Your cashier counts first and sees the answer afterwards. A short or over drawer needs a note before the day can close, and a closed day cannot be changed. The money received by Pochi and Till is shown separately, for you to compare with your phone.',
                ]],
            ],
            faq: [
                ['What is an opening float?', 'It is the cash left in the drawer at the start of the day so you can give change. Write it down before the first sale.'],
                ['Should a cashier pay for a shortage?', 'Find the reason first. Many shortages are only recording mistakes. Agree on a clear rule with your cashier before it happens, not on the day.'],
                ['Does Duka Close read my M-Pesa messages?', 'No. It is not connected to your M-Pesa line. It shows what was recorded, and you compare that with your phone.'],
            ],
        },
    },
}
