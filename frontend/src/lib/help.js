/**
 * The help behind the "Help" button: a few steps for the page someone is on, in Swahili and English.
 * **Bold** is the exact name of a button or tab in the app. When you rename one, rename it here too.
 * The first topic whose path matches is used. cashier: replaces the steps for someone who is not the owner.
 */
const TOPICS = [
    {
        path: /^\/$/,
        en: {
            title: 'Starting the day',
            steps: [
                'Count the cash in the drawer before the first sale.',
                'Type the amount and tap **Open day**. Type 0 if the drawer is empty.',
                'Tap **New sale** to sell.',
                'In the evening, tap **Close day** to count the drawer again and finish.',
            ],
            tip: 'You open the day once each morning. If yesterday was never closed, close it first.',
        },
        sw: {
            title: 'Kuanza siku',
            steps: [
                'Hesabu pesa taslimu zilizo kwenye droo kabla ya kuuza.',
                'Andika kiasi hicho kisha gusa **Open day**. Andika 0 kama droo haina kitu.',
                'Gusa **New sale** ili kuuza.',
                'Jioni, gusa **Close day** ili kuhesabu droo tena na kumaliza siku.',
            ],
            tip: 'Unafungua siku mara moja kila asubuhi. Kama siku ya jana haikufungwa, ifunge kwanza.',
        },
    },
    {
        path: /^\/sell$/,
        en: {
            title: 'Making a sale',
            steps: [
                'Tap each item the customer is buying. Type a name in the search box to find it faster. For shoes and clothes, tap the size next.',
                'Tap **Review sale** and correct the quantities. Did the customer bargain? Tap **Change price** and type what you agreed.',
                'Tap how they paid: **Cash**, **Pochi**, **Till** or **Deni**.',
                'Read the last button. If the amount and the way of paying are right, tap it.',
            ],
            tip: 'You see **Change price** only on items the owner lets customers bargain on. An item you cannot tap has no price or no stock.',
        },
        sw: {
            title: 'Kuuza',
            steps: [
                'Gusa kila bidhaa ambayo mteja ananunua. Andika jina kwenye sehemu ya kutafuta ili uipate haraka. Kwa viatu na nguo, kisha gusa saizi.',
                'Gusa **Review sale** kisha urekebishe idadi. Mteja ameomba kupunguziwa bei? Gusa **Change price** kisha uandike bei mliyokubaliana.',
                'Gusa jinsi alivyolipa: **Cash**, **Pochi**, **Till** au **Deni**.',
                'Soma kitufe cha mwisho. Kama kiasi na njia ya malipo ni sahihi, kiguse.',
            ],
            tip: '**Change price** huonekana tu kwa bidhaa ambazo mwenye duka ameruhusu bei ipunguzwe. Bidhaa ambayo huwezi kuigusa haina bei au imeisha.',
        },
    },
    {
        path: /^\/sales\/[^/]+$/,
        en: {
            title: 'One sale',
            steps: [
                'This is the receipt. You can print it or share it with the customer.',
                'Was it a mistake, and the day is still open? Tap **Reverse this sale** and say why.',
                'Did goods come back after the day was closed? The owner records a refund at the bottom of this page.',
            ],
            tip: 'A reversed sale stays in the list with a line through it. The stock goes back by itself.',
        },
        sw: {
            title: 'Mauzo mamoja',
            steps: [
                'Hii ndiyo risiti. Unaweza kuichapisha au kumtumia mteja.',
                'Ulikosea, na siku bado iko wazi? Gusa **Reverse this sale** kisha useme sababu.',
                'Bidhaa zimerudishwa baada ya siku kufungwa? Mwenye duka anarekodi kurudisha pesa chini ya ukurasa huu.',
            ],
            tip: 'Mauzo yaliyofutwa hubaki kwenye orodha yakiwa yamekatwa mstari. Bidhaa zinarudi kwenye stoo zenyewe.',
        },
    },
    {
        path: /^\/sales$/,
        en: {
            title: 'Finding a sale',
            steps: [
                'You are looking at today. Change **Day** to see another one.',
                'Tap a sale to see its receipt.',
                'To correct a mistake, open the sale and tap **Reverse this sale**.',
            ],
        },
        sw: {
            title: 'Kutafuta mauzo',
            steps: [
                'Unaona mauzo ya leo. Badilisha **Day** ili uone siku nyingine.',
                'Gusa mauzo ili uone risiti yake.',
                'Ili kurekebisha kosa, fungua mauzo hayo kisha gusa **Reverse this sale**.',
            ],
        },
    },
    {
        path: /^\/deni\/[^/]+$/,
        en: {
            title: 'One customer’s deni',
            steps: [
                'When they pay, choose how, type the amount and tap **Collect**. **Pay in full** fills in everything they owe.',
                'To remind them, tap **Remind on WhatsApp**. You can change the words before you send.',
                'Every deni and every payment is listed below.',
            ],
            tip: 'Collecting deni is not a new sale. It is money for a sale you already recorded.',
        },
        sw: {
            title: 'Deni la mteja mmoja',
            steps: [
                'Akilipa, chagua njia ya malipo, andika kiasi kisha gusa **Collect**. **Pay in full** inajaza deni lote.',
                'Ili kumkumbusha, gusa **Remind on WhatsApp**. Unaweza kubadilisha maneno kabla ya kutuma.',
                'Kila deni na kila malipo yako kwenye orodha hapa chini.',
            ],
            tip: 'Kukusanya deni si mauzo mapya. Ni pesa za mauzo uliyokwisha kurekodi.',
        },
    },
    {
        path: /^\/deni$/,
        en: {
            title: 'Who owes you',
            steps: [
                'Tap a customer to collect a payment or send a reminder.',
                'To give new deni, make a normal sale and choose **Deni** when you are asked how it was paid.',
            ],
        },
        sw: {
            title: 'Nani anadaiwa',
            steps: [
                'Gusa mteja ili upokee malipo au umtumie ukumbusho.',
                'Ili kumpa mtu deni jipya, uza kama kawaida kisha uchague **Deni** unapoulizwa jinsi alivyolipa.',
            ],
        },
    },
    {
        path: /^\/close$/,
        en: {
            title: 'Closing the day',
            steps: [
                'Record everything first: all sales, deni payments and expenses.',
                'Count all the cash in the drawer. Leave out Pochi and till money. Type it and tap **Count**.',
                'If the drawer is short or over, write why.',
                'Tap **Close day**, then **Yes, close the day**.',
            ],
            tip: 'If the drawer is short, look for an expense nobody recorded, or a Pochi sale recorded as cash. A closed day cannot be opened again.',
        },
        sw: {
            title: 'Kufunga siku',
            steps: [
                'Rekodi kila kitu kwanza: mauzo yote, malipo ya deni na matumizi.',
                'Hesabu pesa taslimu zote kwenye droo. Usihesabu za Pochi na till. Andika kiasi kisha gusa **Count**.',
                'Kama pesa zimepungua au zimezidi, andika sababu.',
                'Gusa **Close day**, kisha **Yes, close the day**.',
            ],
            tip: 'Pesa zikipungua, tafuta matumizi ambayo hayakurekodiwa, au mauzo ya Pochi yaliyorekodiwa kama cash. Siku ikifungwa haiwezi kufunguliwa tena.',
        },
    },
    {
        path: /^\/closes/,
        en: {
            title: 'Past days',
            steps: [
                'Each closed day is kept here exactly as it was that evening.',
                'Tap a day to see its sales, its cash and any difference.',
                'Tap **Share on WhatsApp** or **Print** to send or keep a copy.',
            ],
        },
        sw: {
            title: 'Siku zilizopita',
            steps: [
                'Kila siku iliyofungwa inabaki hapa kama ilivyokuwa jioni hiyo.',
                'Gusa siku ili uone mauzo, pesa taslimu na tofauti yoyote.',
                'Gusa **Share on WhatsApp** au **Print** ili kutuma au kuweka nakala.',
            ],
        },
    },
    {
        path: /^\/stock\/new$/,
        en: {
            title: 'Adding an item',
            steps: [
                'Type the name the way your cashiers say it, and choose how you sell it.',
                'Type the selling price for one. If customers bargain, tick the box and type the lowest price you accept.',
                'Count what is on the shelf, and type what you buy it for.',
                'Tap **Save item**. The page clears so you can add the next one.',
            ],
            tip: 'Shoes or clothes? Tap **Shoes or clothes?** at the top to add every size together. For a sack or carton, tick the box, say how many are inside, and type what one sack costs you.',
        },
        sw: {
            title: 'Kuongeza bidhaa',
            steps: [
                'Andika jina kama wauzaji wako wanavyoliita, kisha uchague jinsi unavyoiuza.',
                'Andika bei ya kuuza moja. Kama wateja huomba kupunguziwa, weka alama kwenye kisanduku na uandike bei ya chini kabisa unayokubali.',
                'Hesabu zilizo kwenye rafu, kisha andika bei unayonunulia.',
                'Gusa **Save item**. Ukurasa unajisafisha ili uongeze nyingine.',
            ],
            tip: 'Viatu au nguo? Gusa **Shoes or clothes?** hapo juu ili uongeze saizi zote pamoja. Kama unanunua kwa gunia au katoni, weka alama kwenye kisanduku, andika zilizo ndani ni ngapi, na bei ya gunia moja.',
        },
    },
    {
        path: /^\/stock\/new\/sizes$/,
        en: {
            title: 'Adding shoes or clothes',
            steps: [
                'Type the name without the size, like Nike Air.',
                'Tap every size and colour you have. If one is not there, type it in the box below.',
                'Type the selling price. If customers bargain, tick the box and type the lowest price you accept.',
                'Type how many you have of each size, and what you buy one for. Leave a box empty if you have none.',
                'Tap **Save item**. Your sizes and colours stay chosen for the next one.',
            ],
            tip: 'It also works for perfume: type 50 ml, 100 ml as the sizes. If one size has another price, open that size afterwards and change it under **Price**.',
        },
        sw: {
            title: 'Kuongeza viatu au nguo',
            steps: [
                'Andika jina bila saizi, kama Nike Air.',
                'Gusa kila saizi na kila rangi uliyo nayo. Kama moja haipo, iandike kwenye kisanduku cha chini.',
                'Andika bei ya kuuza. Kama wateja huomba kupunguziwa, weka alama kwenye kisanduku na uandike bei ya chini kabisa unayokubali.',
                'Andika una ngapi za kila saizi, na bei unayonunulia moja. Acha kisanduku wazi kama huna.',
                'Gusa **Save item**. Saizi na rangi zako zinabaki zimechaguliwa kwa bidhaa inayofuata.',
            ],
            tip: 'Inafaa pia kwa manukato: andika 50 ml, 100 ml kama saizi. Kama saizi moja ina bei tofauti, ifungue baadaye na ubadilishe bei kwenye **Price**.',
        },
    },
    {
        path: /^\/stock\/product\/[^/]+$/,
        en: {
            title: 'One item in many sizes',
            steps: [
                'The boxes show how many are left of each size.',
                'New delivery? Under **Add stock**, type how many came of each size and what one cost you.',
                'Under **Price**, change the price of every size together.',
                'Under **Add sizes**, add a size or colour you did not have before.',
                'Tap one size to correct its number, give it its own price or see its history.',
            ],
        },
        sw: {
            title: 'Bidhaa moja yenye saizi nyingi',
            steps: [
                'Visanduku vinaonyesha zimebaki ngapi za kila saizi.',
                'Bidhaa mpya zimefika? Kwenye **Add stock**, andika ngapi zimefika za kila saizi na bei uliyonunulia moja.',
                'Kwenye **Price**, badilisha bei ya saizi zote pamoja.',
                'Kwenye **Add sizes**, ongeza saizi au rangi ambayo hukuwa nayo.',
                'Gusa saizi moja ili kurekebisha idadi yake, kuipa bei yake au kuona historia yake.',
            ],
        },
        cashier: {
            en: { steps: ['The boxes show how many are left of each size.', 'Only the owner can change the price or the stock. Tell them if a number is wrong.'] },
            sw: { steps: ['Visanduku vinaonyesha zimebaki ngapi za kila saizi.', 'Ni mwenye duka tu anayeweza kubadilisha bei au idadi. Mwambie kama nambari si sahihi.'] },
        },
    },
    {
        path: /^\/stock\/import$/,
        en: {
            title: 'Adding many items at once',
            steps: [
                'Make a spreadsheet with one item on each row, and the column names shown on this page. Shoes and clothes need one row for each size.',
                'Save it as CSV and choose the file here.',
                'We check it first and show any mistakes. Nothing is saved until you tap **Import**.',
            ],
            tip: 'Not used to spreadsheets? Send us a photo of your list on WhatsApp, or add the items one by one.',
        },
        sw: {
            title: 'Kuongeza bidhaa nyingi pamoja',
            steps: [
                'Tengeneza spreadsheet yenye bidhaa moja kwa kila mstari, na majina ya safu yaliyo kwenye ukurasa huu. Viatu na nguo huhitaji mstari mmoja kwa kila saizi.',
                'Ihifadhi kama CSV kisha uchague faili hapa.',
                'Tunaikagua kwanza na kuonyesha makosa. Hakuna kinachohifadhiwa hadi uguse **Import**.',
            ],
            tip: 'Hujazoea spreadsheet? Tutumie picha ya orodha yako kwa WhatsApp, au ongeza bidhaa moja moja.',
        },
    },
    {
        path: /^\/stock\/[^/]+$/,
        en: {
            title: 'One item',
            steps: [
                'New delivery? Under **Add stock**, type how many came and the total you paid.',
                'Damaged, expired, lost or miscounted? Use **Correct**. The day must be open.',
                'Under **Price**, change the selling price, the lowest price you accept, or when to be warned about low stock.',
                '**History** shows every change and who made it.',
            ],
        },
        sw: {
            title: 'Bidhaa moja',
            steps: [
                'Bidhaa mpya zimefika? Kwenye **Add stock**, andika ngapi zimefika na jumla uliyolipa.',
                'Zimeharibika, zimeisha muda, zimepotea au zilihesabiwa vibaya? Tumia **Correct**. Lazima siku iwe imefunguliwa.',
                'Kwenye **Price**, badilisha bei ya kuuza, bei ya chini kabisa unayokubali, au kiwango cha kuonywa zikikaribia kuisha.',
                '**History** inaonyesha kila badiliko na aliyelifanya.',
            ],
        },
        cashier: {
            en: { steps: ['Here you can see the price and how much is left.', 'Only the owner can change the price or the stock. Tell them if a number is wrong.'] },
            sw: { steps: ['Hapa unaona bei na kiasi kilichobaki.', 'Ni mwenye duka tu anayeweza kubadilisha bei au idadi. Mwambie kama nambari si sahihi.'] },
        },
    },
    {
        path: /^\/stock$/,
        en: {
            title: 'Your stock',
            steps: [
                'Tap **Add item** for something new. Have a long list? Tap **Import**.',
                'Tap an item to record a delivery, change its price or correct the number.',
                'Sales take items out of stock by themselves.',
            ],
        },
        sw: {
            title: 'Bidhaa zako',
            steps: [
                'Gusa **Add item** kuongeza bidhaa mpya. Una orodha ndefu? Gusa **Import**.',
                'Gusa bidhaa ili kurekodi zilizofika, kubadilisha bei au kurekebisha idadi.',
                'Ukiuza, idadi inapungua yenyewe.',
            ],
        },
        cashier: {
            en: { steps: ['Search for an item to see its price and how much is left.', 'Sales take items out of stock by themselves.', 'Only the owner can add items or change prices.'] },
            sw: { steps: ['Tafuta bidhaa ili uone bei yake na kiasi kilichobaki.', 'Ukiuza, idadi inapungua yenyewe.', 'Ni mwenye duka tu anayeweza kuongeza bidhaa au kubadilisha bei.'] },
        },
    },
    {
        path: /^\/money$/,
        en: {
            title: 'Money that is not a sale',
            steps: [
                'Paid for transport, lunch or anything else? Choose **Money out** and what it was for.',
                'Someone put cash in the drawer that is not from a sale? Choose **Money in**.',
                'Type the amount and a short note, then tap **Record**.',
            ],
            tip: 'Do it when it happens. An expense nobody recorded is the usual reason a drawer is short.',
        },
        sw: {
            title: 'Pesa ambazo si mauzo',
            steps: [
                'Umelipia usafiri, chakula au kitu kingine? Chagua **Money out** na ilikuwa ya nini.',
                'Kuna mtu ameweka pesa kwenye droo ambazo si za mauzo? Chagua **Money in**.',
                'Andika kiasi na maelezo mafupi, kisha gusa **Record**.',
            ],
            tip: 'Rekodi papo hapo. Mara nyingi droo hupungua kwa sababu ya matumizi ambayo hayakurekodiwa.',
        },
    },
    {
        path: /^\/owner/,
        en: {
            title: 'How your shops are doing',
            steps: [
                'Choose today, this week or this month at the top.',
                'See what you sold, who is late paying, your estimated profit and what is running low.',
                'Tap a line to see the records behind it. **History** shows who did what.',
            ],
            tip: 'Profit is only as right as the buying prices and expenses you record.',
        },
        sw: {
            title: 'Maduka yako yanaendeleaje',
            steps: [
                'Chagua leo, wiki hii au mwezi huu hapo juu.',
                'Ona ulichouza, wanaochelewa kulipa, makadirio ya faida na bidhaa zinazokaribia kuisha.',
                'Gusa mstari ili uone rekodi zake. **History** inaonyesha nani alifanya nini.',
            ],
            tip: 'Faida ni sahihi ikiwa bei za kununua na matumizi yamerekodiwa vizuri.',
        },
    },
    {
        path: /^\/staff$/,
        en: {
            title: 'Your cashiers',
            steps: [
                'Type their name, phone number and a temporary password, choose the shop, and tap **Add cashier**.',
                'Give them the password. They choose their own the first time they sign in.',
                'Forgot a password? Find their name and tap **Reset password**.',
            ],
            tip: 'Give each person their own account. Then every sale shows who made it. Cashiers never see your profit.',
        },
        sw: {
            title: 'Wauzaji wako',
            steps: [
                'Andika jina lao, nambari ya simu na nywila ya muda, chagua duka, kisha gusa **Add cashier**.',
                'Wape nywila hiyo. Watachagua yao wenyewe wakiingia mara ya kwanza.',
                'Wamesahau nywila? Tafuta jina lao kisha gusa **Reset password**.',
            ],
            tip: 'Mpe kila mtu akaunti yake. Hivyo kila mauzo yanaonyesha aliyeuza. Wauzaji hawaoni faida yako.',
        },
    },
    {
        path: /^\/shops$/,
        en: {
            title: 'Your shops',
            steps: [
                'Type the name you and your cashiers call the shop, and tap **Add shop**.',
                'Items are shared by all your shops. Each shop has its own stock, prices and drawer.',
                'Change the shop you are working in at the top of the page.',
            ],
        },
        sw: {
            title: 'Maduka yako',
            steps: [
                'Andika jina ambalo wewe na wauzaji wako mnaliita duka, kisha gusa **Add shop**.',
                'Bidhaa ni za maduka yote. Kila duka lina idadi yake, bei zake na droo yake.',
                'Badilisha duka unalofanyia kazi juu ya ukurasa.',
            ],
        },
    },
    {
        path: /^\/account\/password$/,
        en: { title: 'Changing your password', steps: ['Type the password you use now, then the new one.', 'Do not share it, even with someone who works with you.'], tip: 'Cashiers who forget theirs should ask the owner to reset it.' },
        sw: { title: 'Kubadilisha nywila', steps: ['Andika nywila unayotumia sasa, kisha mpya.', 'Usimpe mtu yeyote, hata mnayefanya kazi pamoja.'], tip: 'Muuzaji akisahau yake, amwombe mwenye duka aiweke upya.' },
    },
    {
        path: /.*/,
        en: {
            title: 'Finding your way',
            steps: [
                '**Home** opens the day. **Sell** records a sale.',
                '**More** has everything else: closing the day, stock, expenses and past days.',
                'Tap **Help** on any page to see how that page works.',
            ],
        },
        sw: {
            title: 'Jinsi ya kutumia',
            steps: [
                '**Home** ni ya kufungua siku. **Sell** ni ya kurekodi mauzo.',
                '**More** ina mengine yote: kufunga siku, bidhaa, matumizi na siku zilizopita.',
                'Gusa **Help** kwenye ukurasa wowote ili uone jinsi unavyofanya kazi.',
            ],
        },
    },
]

/** { title, steps, tip } for the page at this path. */
export function helpFor(pathname, language, isOwner) {
    const topic = TOPICS.find((t) => t.path.test(pathname.replace(/(.)\/$/, '$1')))
    return { ...topic[language], ...(isOwner ? null : topic.cashier?.[language]) }
}

/** The message that opens in WhatsApp, so you know who is asking and about what before you reply. */
export function questionText({ language, page, shopName, name, isOwner }) {
    return (language === 'sw'
        ? ['Habari Duka Close, naomba msaada.', `Ukurasa: ${page}`, shopName && `Duka: ${shopName}`,
            `Mimi ni: ${name} (${isOwner ? 'mwenye duka' : 'muuzaji'})`, '', 'Swali langu: ']
        : ['Hello Duka Close, I need help.', `Page: ${page}`, shopName && `Shop: ${shopName}`,
            `I am: ${name} (${isOwner ? 'owner' : 'cashier'})`, '', 'My question: ']
    ).filter((line) => line !== undefined && line !== null && line !== false).join('\n')
}
