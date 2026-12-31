// Kiswahili. Must hold exactly the same keys as en.js: 'npm run check' compares them.
// A fluent speaker should read this before the site goes live.

import guides from './guides.sw.js'

export default {
    lang: 'sw',
    name: 'Kiswahili',
    paths: { home: '/sw/', terms: '/sw/masharti/', privacy: '/sw/faragha/',
        pos: '/sw/pos-kwa-maduka-madogo/', deni: '/sw/daftari-la-madeni/', stock: '/sw/usimamizi-wa-stoki/', cash: '/sw/kulinganisha-pesa-na-mpesa/' },
    guides,

    meta: {
        title: 'Programu ya duka: mauzo, stoki na madeni | DigiDuka',
        description: 'Duka Close kutoka DigiDuka: rekodi mauzo, M-Pesa, madeni, stoki na matumizi kwenye simu, na ujue kila jioni kama pesa ziko sawa. Bure kwa siku {trialDays}.',
    },

    nav: { features: 'Inachofanya', how: 'Inavyofanya kazi', pricing: 'Bei', contact: 'Wasiliana nasi', login: 'Ingia', skip: 'Ruka hadi maudhui', menu: 'Menyu' },

    hero: {
        eyebrow: 'Duka Close, kutoka DigiDuka',
        title: 'Jua hasa duka lako limepata nini leo.',
        lead: 'Duka Close ni daftari la jioni kwa maduka ya Kenya: POS rahisi na programu ya stoki kwenye simu yako. Rekodi mauzo, M-Pesa, madeni na matumizi yanapotokea, hesabu pesa za droo jioni, na uone papo hapo kama pesa ziko sawa.',
        primary: 'Anza majaribio ya bure ya siku {trialDays}',
        secondary: 'Piga {phoneDisplay}',
        note: 'Tunakuwekea pamoja nawe. Hakuna kadi wala malipo.',
        points: ['Pesa taslimu, Pochi, Till na deni', 'Inafanya kazi kwenye simu janja yoyote', 'Makeshia hawaoni faida yako'],
    },

    // Picha za programu ni skrini halisi, kutoka kwa duka la mfano.
    visual: {
        phoneAlt: 'Skrini ya kufunga siku katika Duka Close: KSh 3,673 zinatarajiwa kwenye droo, KSh 3,623 zimehesabiwa, pungufu kwa KSh 50.',
        sales: ['Mauzo ya leo', 'KSh 7,004', 'Mauzo 18'],
        short: ['Droo', 'Pungufu kwa KSh 50', 'Maelezo yanahitajika kabla siku haijafungwa'],
        appNote: 'Skrini halisi za Duka Close, kwa duka la mfano. Programu yenyewe iko kwa Kiingereza.',
    },

    story: {
        eyebrow: 'Imetengenezwa kwa ajili ya duka',
        title: 'Imejengwa kulingana na jinsi duka la Kenya linavyoendeshwa kweli.',
        lead: 'Pesa taslimu na M-Pesa bega kwa bega. Wateja wanaolipa mwisho wa mwezi. Droo inayopaswa kuhesabiwa kila usiku, mara nyingi na mtu mwingine. Duka Close imetengenezwa kwa ajili ya duka, kioski na mini-mart, na kwa mwenye duka asiyeweza kuwepo siku nzima.',
        photoAlt: 'Mwenye duka akitundika pakiti za vitafunio ndani ya wavu wa chuma wa duka lake.',
        photo2Alt: 'Mwenye duka akimmiminia mteja mafuta ya kupikia kwenye kaunta ya duka lake.',
    },

    problem: {
        title: 'Mwisho wa siku haupaswi kuwa wa kubahatisha.',
        items: [
            ['Pesa hazilingani kamwe', 'Kuna kitu kimepungua, na kufikia asubuhi hakuna anayekumbuka kwa nini.'],
            ['Madeni yako kwenye daftari la mazoezi', 'Kurasa hupotea, tarehe za kulipa hupita, na wateja husahau wanadaiwa kiasi gani.'],
            ['Faida inaonekana kwa kuchelewa', 'Unagundua kwamba duka limepata hasara mwisho wa mwezi tu, kama utagundua kabisa.'],
        ],
    },

    features: {
        title: 'Kila kitu daftari la jioni linachohitaji. Hakuna kisichohitajika.',
        // Kila moja ya haya linaonyeshwa kando ya skrini halisi ya programu
        showcase: [
            ['Kila mauzo, kwa njia yoyote ya malipo', 'Pesa taslimu, Pochi la Biashara, Till au deni, au mauzo moja yaliyogawanywa kwa njia kadhaa. Mauzo yaliyoingizwa kimakosa hubatilishwa kwa sababu iliyoandikwa, kamwe hayafutwi.'],
            ['Madeni yasiyosahaulika', 'Wateja wanahifadhiwa kwa nambari zao za simu, kila deni na tarehe yake ya kulipa. Malipo hupunguza deni la zamani zaidi kwanza, na unaona nani amechelewa kulipa na kwa muda gani.'],
            ['Faida unayoweza kuona', 'Leo, wiki hii na mwezi huu: mauzo, gharama ya bidhaa, matumizi na makadirio ya faida, ukilinganisha na kipindi kilichopita. Ni mwenye duka pekee anayeona takwimu hizi.'],
            ['Zaidi ya duka moja', 'Kila duka hufungua na kufunga siku yake. Unaona maduka yote pamoja, au moja moja.'],
        ],
        more: 'Na katika kila mpango',
        grid: [
            ['Hesabu ya droo inayosema ukweli', 'Duka Close inakokotoa kiasi kinachopaswa kuwa kwenye droo. Keshia wako anahesabu kilichopo. Tofauti yoyote inaonekana papo hapo, na droo iliyopungua au kuzidi inahitaji maelezo kabla siku haijafungwa.'],
            ['Stoki inayojihesabu', 'Mizigo inayoletwa, mauzo, bidhaa zilizorudishwa na zilizoharibika husasisha stoki papo hapo. Orodha ya stoki inayokaribia kuisha inakuambia cha kununua. Leta bidhaa zako kutoka kwenye spreadsheet.'],
            ['Makeshia unaoweza kuwaamini', 'Makeshia hurekodi mauzo lakini hawaoni gharama zako wala faida. Kila kitu kina jina na saa yake, katika historia unayoweza kutafuta.'],
            ['Kwenye simu uliyo nayo tayari', 'Inafanya kazi kwenye kivinjari cha simu: hakuna cha kusakinisha. Kila mtu huingia kwa nambari yake ya simu.'],
        ],
        shots: {
            sell: 'Kuuza katika Duka Close: bidhaa tano zimechaguliwa, jumla KSh 890.',
            pay: 'Kulipia mauzo hayo: KSh 300 pesa taslimu na KSh 590 kwa Pochi la Biashara.',
            deni: 'Orodha ya madeni: wateja watatu wanaodaiwa KSh 1,891 kwa jumla, kila mmoja na tarehe ya kulipa.',
            overview: 'Muhtasari wa mwenye duka: mauzo ya leo katika maduka yote mawili.',
            closes: 'Ubao wa kufunga wa mwenye duka: duka moja bado liko wazi, jingine limefungwa likiwa pungufu kwa KSh 50, pamoja na maelezo ya keshia.',
        },
    },

    how: {
        title: 'Siku inavyokwenda',
        steps: [
            ['Asubuhi', 'Fungua siku kwa pesa zilizo kwenye droo. Hesabu ya jana usiku tayari imependekezwa.'],
            ['Mchana', 'Rekodi kila mauzo, malipo ya deni na matumizi yanapotokea. Inachukua sekunde chache.'],
            ['Jioni', 'Hesabu droo na ufunge siku. Siku iliyofungwa huhifadhiwa kama ilivyo, na haiwezi kubadilishwa baadaye.'],
        ],
        setupTitle: 'Tunakuwekea kila kitu',
        setup: 'Tupigie au utuandikie WhatsApp. Tunaunda duka lako pamoja nawe, tunaingiza bidhaa zako na kuongeza makeshia wako, ili uanze kurekodi siku ya kwanza.',
    },

    pricing: {
        title: 'Bei',
        lead: 'Kila mpango una kila kitu kilichotajwa hapo juu. Mipango inatofautiana tu kwa idadi ya maduka unayoendesha. Anza kwa siku {trialDays} bure; baada ya hapo, lipa kila mwezi kwa M-Pesa.',
        plans: [
            ['Starter', 'Duka moja'],
            ['Growth', 'Hadi maduka matatu'],
            ['Business', 'Maduka mengi kadri unavyohitaji'],
        ],
        includes: ['Huduma zote', 'Makeshia bila kikomo', 'Bidhaa na mauzo bila kikomo'],
        price: 'Piga simu kujua bei',
        cta: 'Uliza bei kwa WhatsApp',
        start: 'Anza bure',
        trial: 'Siku {trialDays} bure',
    },

    faq: {
        title: 'Maswali ambayo maduka huuliza',
        items: [
            ['Je, ninahitaji kompyuta?', 'Hapana. Duka Close inafanya kazi kwenye kivinjari cha simu janja yoyote, tablet au kompyuta.'],
            ['Je, inafanya kazi bila intaneti?', 'Hapana. Duka Close inahitaji data ili kurekodi mauzo. Inatumia data kidogo.'],
            ['Je, keshia wangu anaweza kuona ninapata kiasi gani?', 'Hapana. Makeshia hurekodi mauzo, madeni na matumizi na kuhesabu droo. Gharama, faida na ripoti ni za mwenye duka pekee.'],
            ['Nani anaweza kuona rekodi za duka langu?', 'Watu unaowaongeza tu. Rekodi za kila biashara zimetenganishwa na za biashara nyingine zote.'],
            ['Nini hutokea majaribio yakiisha?', 'Tuambie mpango unaotaka na ulipe kwa M-Pesa. Malipo yakichelewa, unapata siku {graceDays} za ziada pamoja na ukumbusho. Baada ya hapo rekodi zako zinaendelea kusomeka, na bado unaweza kufunga siku iliyo wazi, hadi utakapolipa.'],
            ['Je, ninaweza kuacha?', 'Ndiyo. Unalipa mwezi kwa mwezi, na hakuna mkataba wa kuvunja.'],
        ],
    },

    contact: {
        title: 'Ongea nasi',
        lead: 'Tunajibu simu na ujumbe wa WhatsApp, na tunawawekea maduka mapya sisi wenyewe.',
        whatsapp: 'WhatsApp',
        call: 'Piga simu',
        email: 'Barua pepe',
        where: 'Tulipo',
        whatsappText: 'Habari, ningependa kujaribu Duka Close kwa duka langu.',
        priceText: 'Habari, ningependa kujua bei ya Duka Close.',
        photoAlt: 'Duka la wakala wa M-Pesa na Equity jijini Nairobi.',
    },

    footer: {
        tagline: 'Daftari la jioni la duka lako.',
        terms: 'Masharti ya huduma',
        privacy: 'Sera ya faragha',
        login: 'Ingia kwenye Duka Close',
        rights: 'Haki zote zimehifadhiwa.',
        photos: 'Picha',
        cropped: 'zimekatwa',
    },

    notFound: { title: 'Ukurasa haupatikani', lead: 'Ukurasa huo haupo.', back: 'Rudi kwenye ukurasa wa mwanzo' },

    legal: {
        updated: 'Ilisasishwa mwisho',
        draft: 'Hii ni hati iliyoandikwa kwa lugha rahisi. Kama kuna jambo lisiloeleweka, tuulize.',
        langNote: 'Hii ni tafsiri ya Kiswahili. Kukiwa na tofauti kati yake na toleo la Kiingereza, toleo la Kiingereza ndilo litakalotumika.',
    },

    // ------------------------------------------------------------------ masharti ya huduma

    terms: {
        title: 'Masharti ya huduma',
        sections: [
            ['Sisi ni nani', [
                'Masharti haya ni makubaliano kati yako na {legalName} (“DigiDuka”, “sisi”), wa {town}, {country}, kuhusu matumizi yako ya Duka Close, huduma ya kutunza rekodi za duka iliyo {appUrl}.',
                'Kwa kufungua akaunti au kutumia Duka Close, unakubali masharti haya. Ukiitumia kwa ajili ya biashara, unakubali kwa niaba ya biashara hiyo.',
            ]],
            ['Huduma', [
                'Duka Close humwezesha mwenye duka kurekodi mauzo, malipo, madeni (mikopo ya wateja), matumizi, stoki na hesabu za pesa, kufunga kila siku ya biashara, na kuona ripoti zake.',
                'Takwimu zinazoonyeshwa na Duka Close zinakokotolewa kutokana na kile wewe na wafanyakazi wako mnachorekodi. Ni chombo cha kuendesha duka lako, si ushauri wa uhasibu, kodi wala sheria. Una jukumu la kuzikagua na kutunza rekodi zozote ambazo sheria inataka biashara yako iwe nazo.',
            ]],
            ['Akaunti yako na watu wako', [
                'Mwenye akaunti ndiye anayeamua nani anafanya kazi ndani yake. Una jukumu kwa kila mtu unayemwongeza, kama makeshia wako, na kwa kile wanachorekodi.',
                'Weka nywila zako siri. Tujulishe mara moja ukidhani mtu mwingine ametumia akaunti yako. Tunaweza kufunga akaunti ili kuilinda.',
                'Ni lazima utupe taarifa za kweli, ikiwemo nambari ya simu iliyo yako.',
            ]],
            ['Majaribio, mipango na malipo', [
                'Biashara mpya inaweza kutumia Duka Close bure kwa siku {trialDays}. Baada ya hapo, huduma hulipiwa kila mwezi, mapema, kulingana na mpango utakaochagua. Mipango inatofautiana kwa idadi ya maduka inayoruhusu.',
                'Bei hukubaliwa nawe kabla ya kulipa. Tunaweza kubadilisha bei kwa notisi ya angalau siku 30, na mabadiliko yataanza kutumika kwenye malipo yako ya kwanza baada ya notisi hiyo.',
                'Unalipa kwa M-Pesa kama tutakavyokuelekeza. Malipo hayarudishwi, isipokuwa pale sheria inapotaka hivyo.',
                'Malipo yakichelewa, una siku {graceDays} za ziada ukitumia huduma kikamilifu. Baada ya hapo akaunti inakuwa ya kusoma tu: unaweza kuona rekodi zako na kufunga siku iliyo wazi, lakini huwezi kurekodi kitu kipya. Malipo yasipofanyika bado, tunaweza kusimamisha akaunti.',
            ]],
            ['Rekodi zako', [
                'Rekodi unazoweka kwenye Duka Close ni mali yako. Tunazitumia tu kukupa huduma, kama sera yetu ya faragha inavyoeleza.',
                'Ni lazima uwe na haki ya kurekodi unachorekodi. Hii ni pamoja na majina na nambari za simu za wateja wako wa deni: wajulishe wateja wako kwamba unazihifadhi, na uzitumie kwa ajili ya duka lako tu.',
            ]],
            ['Matumizi ya haki', [
                'Usitumie Duka Close kuvunja sheria, kurekodi kitu usicho na haki nacho, kujaribu kufikia rekodi za biashara nyingine, kujaribu au kulemea mifumo yetu bila ruhusa yetu, au kuiuza huduma hii kwa wengine.',
                'Tunaweza kusimamisha akaunti inayovunja sheria hizi au inayohatarisha huduma au watumiaji wengine. Pale tunapoweza, tutakuonya kwanza.',
            ]],
            ['Upatikanaji na mabadiliko', [
                'Tunajitahidi kuhakikisha Duka Close inafanya kazi na rekodi zako ziko salama, lakini hatuwezi kuahidi kwamba itapatikana kila wakati au haitakuwa na makosa. Inahitaji intaneti ili kufanya kazi.',
                'Tunaiboresha huduma kadri muda unavyokwenda na tunaweza kubadilisha au kuondoa baadhi ya vipengele. Mabadiliko yakiondoa kitu muhimu kwako, tuambie.',
            ]],
            ['Uwajibikaji', [
                'Duka Close inatolewa kama ilivyo. Kwa kadri sheria inavyoruhusu, hatuwajibiki kwa hasara zisizo za moja kwa moja, kama kupoteza faida au biashara, na jumla ya uwajibikaji wetu kwako kwa dai lolote ni kiasi ulichotulipa katika miezi mitatu kabla ya dai hilo kutokea.',
                'Hakuna chochote katika masharti haya kinachopunguza haki uliyo nayo chini ya sheria za Kenya isiyoweza kupunguzwa, ikiwemo chini ya Sheria ya Kulinda Watumiaji (Consumer Protection Act).',
            ]],
            ['Kumaliza makubaliano', [
                'Unaweza kuacha wakati wowote kwa kutujulisha. Huduma itaendelea hadi mwisho wa mwezi uliolipia.',
                'Tunaweza kumaliza makubaliano kwa notisi ya siku 30, au mara moja ukivunja masharti haya kwa kiasi kikubwa.',
                'Akaunti ikifungwa, tunahifadhi rekodi zake kwa siku {deleteAfterCancelDays}, ili ubadilishe nia au utuombe nakala, kisha tunazifuta, isipokuwa chochote ambacho sheria inatutaka tukihifadhi kwa muda mrefu zaidi.',
            ]],
            ['Mabadiliko ya masharti haya', [
                'Tunaweza kusasisha masharti haya. Mabadiliko yakiwa muhimu, tutawajulisha wenye akaunti angalau siku 30 kabla hayajaanza kutumika. Kuendelea kutumia Duka Close baada ya hapo kunamaanisha unakubali masharti mapya.',
            ]],
            ['Sheria na migogoro', [
                'Masharti haya yanaongozwa na sheria za Kenya. Tukitofautiana, tutajaribu kwanza kulimaliza kwa mazungumzo. Hilo likishindikana, mahakama za Kenya zitaamua.',
            ]],
            ['Mawasiliano', [
                'Piga simu au tuandikie WhatsApp kwa {phoneDisplay}, au tuma barua pepe kwa {email}.',
            ]],
        ],
    },

    // ------------------------------------------------------------------ sera ya faragha

    privacy: {
        title: 'Sera ya faragha',
        sections: [
            ['Sisi ni nani', [
                '{legalName} (“DigiDuka”, “sisi”), wa {town}, {country}, ndio wanaoendesha Duka Close. Sera hii inaeleza ni data gani binafsi tunayoshughulikia, kwa nini, na haki zako chini ya Sheria ya Kulinda Data ya Kenya ya mwaka 2019 (Data Protection Act, 2019).',
                'Kwa taarifa za watu wanaotumia Duka Close (wenye maduka na makeshia) na taarifa za malipo ya wateja wetu, sisi ndio <strong>mdhibiti wa data</strong>. Kwa rekodi ambazo duka huhifadhi kuhusu wateja wake, kama majina na nambari za simu za wateja wa deni, <strong>duka ndilo mdhibiti wa data</strong>, na sisi tunazishughulikia kwa niaba ya duka, kwa ajili ya kutoa huduma tu.',
            ]],
            ['Tunachokusanya', [
                { ul: [
                    '<strong>Watu wanaotumia Duka Close:</strong> jina, nambari ya simu, nywila iliyohifadhiwa kwa njia iliyofichwa (hashed) pekee, na maduka ambayo kila mtu anafanyia kazi.',
                    '<strong>Rekodi za duka:</strong> bidhaa, bei, gharama na stoki; mauzo na jinsi yalivyolipwa; matumizi na pesa zinazoingia na kutoka pamoja na maelezo yoyote; madeni, malipo ya madeni na madeni yaliyofutwa; hesabu za pesa na ufungaji wa siku. Kila rekodi inaonyesha nani aliiweka na lini.',
                    '<strong>Wateja wa duka:</strong> kwa deni, jina na nambari ya simu ya mteja, anachodaiwa na tarehe ya kulipa.',
                    '<strong>Malipo:</strong> jina la biashara yako, mpango wako, na malipo unayofanya, ikiwemo nambari za muamala za M-Pesa.',
                    '<strong>Rekodi za usalama:</strong> anwani ya intaneti (IP) iliyotumika kuingia au kutuma ombi, na majaribio ya kuingia yaliyoshindikana, huhifadhiwa ili kulinda akaunti dhidi ya wavamizi.',
                ] },
                'Hatukusanyi PIN za M-Pesa, nambari za kadi wala nambari za kitambulisho, na hatuzihitaji.',
            ]],
            ['Kwa nini tunaitumia', [
                { ul: [
                    'Kukupa huduma ya Duka Close kulingana na makubaliano yetu: kukuingiza, kuhifadhi rekodi zako na kukuonyesha ripoti zako.',
                    'Kulinda usalama wa akaunti na rekodi, na kugundua na kurekebisha matatizo.',
                    'Kukutoza malipo na kuwasiliana nawe kuhusu akaunti yako.',
                    'Kutimiza wajibu wetu wa kisheria.',
                ] },
                'Hatuuzi data binafsi, hatuitumii kwa matangazo, na hatutumii rekodi za duka kwa jambo lolote isipokuwa kulihudumia duka hilo.',
            ]],
            ['Vidakuzi (cookies) na tovuti hii', [
                'Tovuti hii ({siteUrl}) haiweki vidakuzi (cookies) vyovyote na haitumii ufuatiliaji wala takwimu za wageni. Programu ya Duka Close inatumia vidakuzi viwili, vyote vinahitajika ili ifanye kazi: kimoja kinakuweka ukiwa umeingia, na kingine kinalinda akaunti yako dhidi ya maombi ya kughushi. Haitumii vingine vyovyote.',
            ]],
            ['Nani mwingine anaishughulikia', [
                'Seva zetu tunazikodisha kutoka kwa kampuni ya kuhifadhi data (hosting), ambayo inatuhifadhia data na hairuhusiwi kuitumia kwa jambo lingine. Tunaweza pia kutoa data pale sheria inapotutaka, kwa mfano kwa mahakama au mamlaka husika.',
                'Duka jipya likijisajili, tunajitumia barua pepe yenye jina la duka, mpango wake, na jina na nambari ya simu ya mwenye duka, ili tuweze kumpigia. Resend, kampuni inayotutumia barua pepe, ndiyo inayoufikisha ujumbe huo, na Zoho, kampuni inayotuhifadhia barua pepe, ndiyo inayouhifadhi.',
                'Rekodi za kila biashara zimetenganishwa. Watu wa biashara moja hawawezi kuona rekodi za biashara nyingine.',
            ]],
            ['Data inayohifadhiwa nje ya Kenya', [
                'Seva zetu ziko nje ya Kenya, kwa hiyo data unayorekodi kwenye Duka Close inahifadhiwa nje ya Kenya. Tunafanya hivyo chini ya kinga zinazotakiwa na Sheria ya Kulinda Data, ikiwemo kampuni inayolazimika kulinda data na kuitumia kwa maelekezo yetu tu.',
            ]],
            ['Tunaihifadhi kwa muda gani', [
                { ul: [
                    'Akaunti yako na rekodi za duka: kwa muda wote unaotumia Duka Close. Akaunti ikifungwa, kwa siku {deleteAfterCancelDays}, kisha zinafutwa.',
                    'Anwani za intaneti (IP) kwenye kumbukumbu za seva zetu: siku {accessLogDays}.',
                    'Rekodi za malipo: kwa muda unaotakiwa na sheria za kodi.',
                ] },
            ]],
            ['Tunavyoilinda', [
                'Mawasiliano yamesimbwa (HTTPS). Nywila huhifadhiwa kwa njia iliyofichwa (hashed) pekee. Majaribio ya kuingia yakishindikana mara kadhaa, akaunti hufungwa kwa muda. Mauzo, ufungaji wa siku na rekodi nyingine hazibadilishwi kimyakimya: marekebisho ni rekodi mpya yenye sababu, ili historia ibaki ya kweli.',
            ]],
            ['Haki zako', [
                'Una haki ya kuelezwa jinsi data yako inavyotumika, kuona data tunayohifadhi kukuhusu, kuirekebisha au kuifuta, kupinga matumizi yake, na kupata nakala yake. Ili kutumia haki hizi, wasiliana nasi kupitia maelezo yaliyo hapa chini. Tutakujibu ndani ya muda uliowekwa na sheria.',
                'Kama wewe ni mteja wa duka, tafadhali uliza duka kwanza: ndilo linaloamua linachorekodi kukuhusu. Tutalisaidia duka kukujibu.',
                'Usiporidhika na jibu letu, unaweza kuwasilisha malalamiko kwa Ofisi ya Kamishna wa Kulinda Data (ODPC), www.odpc.go.ke.',
            ]],
            ['Watoto', [
                'Duka Close ni kwa ajili ya biashara na haikusudiwi kwa mtu yeyote aliye chini ya miaka 18.',
            ]],
            ['Mabadiliko', [
                'Tutasasisha sera hii pale tunachofanya kinapobadilika, na tutawajulisha wenye akaunti kuhusu mabadiliko muhimu kabla hayajaanza kutumika.',
            ]],
            ['Mawasiliano', [
                'Piga simu au tuandikie WhatsApp kwa {phoneDisplay}, au tuma barua pepe kwa {email}.',
            ]],
        ],
    },
}
