// Kurasa za mwongozo kwa Kiswahili. Must hold exactly the same keys and list lengths as guides.en.js.
// A fluent speaker should read this before the site goes live.

export default {
    eyebrow: 'Mwongozo',
    title: 'Miongozo ya kuendesha duka',
    lead: 'Msaada rahisi kwa sehemu za duka zinazoleta matatizo mara nyingi zaidi.',
    read: 'Soma mwongozo',
    home: 'Mwanzo',
    questions: 'Maswali ya kawaida',
    more: 'Miongozo mingine',
    ctaTitle: 'Ijaribu kwenye duka lako',
    ctaText: 'Duka Close ni bure kwa siku {trialDays}. Tunakuwekea pamoja nawe, na hakuna kadi ya kuingiza.',

    items: {
        pos: {
            nav: 'POS kwa maduka madogo',
            card: 'Kile ambacho duka linahitaji kweli kutoka kwa POS, na kile kisichohitajika.',
            metaTitle: 'Mfumo wa POS kwa maduka madogo Kenya | Duka Close',
            description: 'Kile ambacho duka, kioski au mini-mart nchini Kenya inahitaji kutoka kwa mfumo wa mauzo: pesa taslimu, M-Pesa na deni pamoja, stoki, makeshia na kufunga siku, kwenye simu.',
            title: 'Mfumo wa POS kwa maduka madogo nchini Kenya',
            lead: 'Duka dogo halihitaji kompyuta ya kaunta, skana na leseni ya kila mwaka. Linahitaji kujua kilichouzwa, kililipwa vipi, na kama pesa ziko sawa usiku huu.',
            shotAlt: 'Kuuza katika Duka Close kwenye simu: bidhaa tano zimechaguliwa, jumla KSh 890.',
            sections: [
                ['POS hufanya nini kwenye duka', [
                    'POS ni kifupi cha “point of sale”: mahali unaporekodi anachonunua mteja na jinsi anavyolipa. Kwenye supamaketi hiyo ni kompyuta yenye skana na droo ya pesa. Kwenye duka, kazi hiyo hiyo inaweza kufanywa kwa simu iliyo mfukoni mwako.',
                    'Kurekodi ni nusu tu ya kazi. Faida yake huja baadaye: nini kimeuzwa leo, nini kinakaribia kuisha, nani bado anadaiwa, na kama pesa za droo zinalingana na mauzo.',
                ]],
                ['Mambo ya kuangalia kabla ya kuchagua', [
                    { ul: [
                        '<strong>Njia zote wanazolipa wateja wako.</strong> Pesa taslimu, Pochi la Biashara, Till na deni, na mauzo moja yaliyogawanywa kati yake, kwa sababu ndivyo watu wanavyolipa kweli.',
                        '<strong>Deni lenye jina na tarehe ya kulipa.</strong> POS inayojua “imelipwa” tu inakurudisha kwenye daftari la mazoezi.',
                        '<strong>Kufunga siku.</strong> Inapaswa kukuambia ni pesa ngapi zinazopaswa kuwa kwenye droo, ili upungufu uonekane usiku huo huo.',
                        '<strong>Kila mtu aingie kivyake.</strong> Keshia wako aweze kuuza bila kuona gharama na faida yako.',
                        '<strong>Historia isiyoweza kubadilishwa kimyakimya.</strong> Kosa lirekebishwe kwa sababu iliyoandikwa, lisifutwe.',
                        '<strong>Bila vifaa maalum.</strong> Kama inahitaji mashine mpya, hesabu hiyo kwenye bei.',
                    ] },
                ]],
                ['Jinsi Duka Close inavyofanya', [
                    'Duka Close inafanya kazi kwenye kivinjari cha simu janja yoyote, tablet au kompyuta, kwa hivyo hakuna cha kusakinisha. Unachagua bidhaa, unachagua mteja analipa vipi, na stoki inapungua yenyewe. Risiti zinaweza kutumwa kutoka kwenye simu au kuchapishwa kutoka kwenye kivinjari.',
                    'Jioni keshia anahesabu droo na Duka Close inaonyesha tofauti. Kama mwenye duka, unaona pia mauzo, matumizi na makadirio ya faida, kwa duka moja au yote pamoja.',
                ]],
                ['Kile isichofanya', [
                    'Ni haki kujua haya kabla ya kuanza. Duka Close inahitaji data ili kurekodi mauzo. Haina skana ya barcode. Haijaunganishwa na laini yako ya M-Pesa: keshia wako anachagua “Pochi” au “Till” na kukagua ujumbe wa malipo kama kawaida. Na ni chombo cha kuweka rekodi, si mfumo wa ankara za kodi.',
                ]],
            ],
            faq: [
                ['Je, ninaweza kutumia simu yangu kama POS?', 'Ndiyo. Duka Close inafanya kazi kwenye kivinjari cha simu. Kila anayeuza huingia kwa nambari yake ya simu.'],
                ['Inagharimu kiasi gani?', 'Ni bure kwa siku {trialDays}, kisha unalipa kila mwezi kwa M-Pesa. Bei inategemea idadi ya maduka unayoendesha: piga simu au WhatsApp {phoneDisplay}.'],
                ['Inachukua muda gani kuanza?', 'Tunafanya pamoja nawe. Unaweza kuandika bidhaa chache na kuanza kuuza siku hiyo hiyo, au kuleta orodha nzima kutoka kwenye spreadsheet.'],
            ],
        },

        deni: {
            nav: 'Kuweka daftari la madeni',
            card: 'Jinsi ya kukopesha bila kupoteza hesabu, wala mteja.',
            metaTitle: 'Daftari la madeni kwa simu kwa maduka | Duka Close',
            description: 'Jinsi ya kusimamia madeni ya duka lako: cha kuandika, jinsi ya kuweka kikomo na tarehe ya kulipa, na jinsi ya kukumbusha kwa heshima. Kwa daftari la madeni kwenye simu.',
            title: 'Daftari la madeni lisilopotea',
            lead: 'Deni huwafanya wateja wazuri warudi. Pia hushikilia pesa unazohitaji kununua stoki. Tofauti iko katika jinsi linavyoandikwa na kufuatiliwa.',
            shotAlt: 'Orodha ya madeni katika Duka Close: wateja watatu wanaodaiwa KSh 1,891 kwa jumla, kila mmoja na tarehe ya kulipa.',
            sections: [
                ['Cha kuandika kila mara', [
                    'Madeni mengi hupotea kwa sababu ya rekodi mbaya, si wateja wabaya. Kwa kila deni, andika:',
                    { ul: [
                        '<strong>Nani:</strong> jina na nambari ya simu. Huenda kuna akina Mary watatu, lakini ni mmoja tu mwenye nambari hiyo.',
                        '<strong>Kiasi gani,</strong> na alichukua nini.',
                        '<strong>Atalipa lini.</strong> Ni vigumu kudai deni lisilo na tarehe.',
                        '<strong>Nani alilitoa,</strong> kama kuna mtu mwingine anayefanya kazi dukani.',
                    ] },
                ]],
                ['Kanuni nne za kudhibiti madeni', [
                    { ol: [
                        '<strong>Amua kikomo kabla hawajaomba.</strong> Mteja anayelipa KSh 500 kwa wakati huenda asiweze KSh 5,000.',
                        '<strong>Kubalianeni tarehe pale kwenye kaunta.</strong> Ni rahisi zaidi kuliko kuitaja baadaye.',
                        '<strong>Kila malipo yapunguze deni la zamani zaidi kwanza,</strong> ili madeni ya zamani yasijifiche nyuma ya mapya.',
                        '<strong>Angalia orodha mara moja kwa wiki.</strong> Ukumbusho baada ya siku tatu ni wa kirafiki. Baada ya miezi mitatu ni ugomvi.',
                    ] },
                ]],
                ['Jinsi ya kudai bila kumpoteza mteja', [
                    'Iwe fupi, sahihi na ya faragha: “Habari Mary, salio lako ni KSh 650 tangu tarehe 3 Juni. Je, unaweza kulipa kufikia Ijumaa?” Kiasi na tarehe kamili haviachi nafasi ya kubishana. Kama hawezi kulipa yote, pokea sehemu na uandike mbele yake.',
                ]],
                ['Jinsi Duka Close inavyoweka madeni yako', [
                    'Kila mteja huhifadhiwa kwa nambari yake ya simu, na kila deni lina tarehe yake ya kulipa. Unaweza kumwekea mteja kikomo cha deni. Malipo hupunguza deni la zamani zaidi kwanza, na unaona nani amechelewa na kwa muda gani.',
                    'Deni linalolipwa kwa pesa taslimu huongezwa kwenye kiasi kinachopaswa kuwa kwenye droo jioni hiyo, ili hesabu yako ya siku ibaki sawa. Kama deni halitalipwa kamwe, unaweza kulifuta kwa sababu iliyoandikwa, na linabaki kwenye historia.',
                ]],
            ],
            faq: [
                ['Je, Duka Close hutuma vikumbusho kwa wateja wangu?', 'Inakuandikia. Fungua ukurasa wa mteja, na ukumbusho uko tayari kwa Kiswahili au Kiingereza, pamoja na salio na tarehe ya kulipa. Mguso mmoja unaufungua kwenye WhatsApp. Unautuma mwenyewe: hakuna kinachotumwa chenyewe.'],
                ['Je, mauzo moja yanaweza kuwa sehemu pesa taslimu na sehemu deni?', 'Ndiyo. Mauzo moja yanaweza kugawanywa kati ya pesa taslimu, Pochi, Till na deni.'],
                ['Je, ni sawa kuhifadhi nambari za simu za wateja?', 'Waambie wateja wako kwamba unazihifadhi, na uzitumie kwa duka lako tu. Sheria ya Ulinzi wa Data ya Kenya inahusu rekodi za duka pia.'],
            ],
        },

        stock: {
            nav: 'Kusimamia stoki yako',
            card: 'Jua cha kununua, kinachokosekana, na kila bidhaa inaleta faida gani kweli.',
            metaTitle: 'Usimamizi wa stoki kwa maduka madogo Kenya | Duka Close',
            description: 'Njia rahisi ya kusimamia stoki ya duka au mini-mart: hesabu mara moja, rekodi mizigo inayoingia, jua wakati wa kuagiza, na ugundue bidhaa zinapotelea wapi.',
            title: 'Usimamizi wa stoki kwa duka dogo',
            lead: 'Rafu tupu hupoteza mauzo, na rafu zilizojaa bidhaa zisizouzika hushikilia pesa zako. Huhitaji mfumo mgumu: hesabu mara moja, kisha rekodi kinachoingia na kinachotoka.',
            shotAlt: 'Muhtasari wa mwenye duka katika Duka Close: mauzo ya leo katika maduka mawili.',
            sections: [
                ['Anza na hesabu moja ya kweli', [
                    'Chagua saa tulivu na uhesabu kilicho kwenye rafu na stoo. Anza na bidhaa ishirini zinazouzika zaidi. Hizo ndizo zenye pesa zako nyingi, na unaweza kuongeza zilizobaki ndani ya wiki.',
                    'Andika kila kipimo <strong>kilikugharimu</strong> kiasi gani pamoja na bei unayouzia. Bila gharama, unaweza kuona mauzo lakini kamwe si faida.',
                ]],
                ['Nunua kwa gunia, uza kwa kilo', [
                    'Hapa ndipo daftari nyingi za stoki hukosea. Kama gunia la sukari la kilo 50 linagharimu KSh 6,000, kilo moja inakugharimu KSh 120. Ukiiuza kwa KSh 150, unapata KSh 30 kwa kilo, au KSh 1,500 kwa gunia zima kama hakuna iliyomwagika au kupotea.',
                    'Weka stoki kwa kipimo <strong>unachouzia</strong>, na ubadilishe kila mzigo kuwa kipimo hicho unapofika.',
                ]],
                ['Jua wakati wa kuagiza', [
                    'Kwa kila bidhaa inayouzika haraka, jiulize unauza ngapi kwa siku na mzigo huchukua siku ngapi kufika. Kama unauza mikate 8 kwa siku na unahitaji siku mbili kupata mingine, agiza ukifikia 16, pamoja na michache ya ziada kwa siku yenye wateja wengi.',
                ]],
                ['Rafu na daftari zisipolingana', [
                    { ul: [
                        '<strong>Bidhaa zilizoharibika au kuisha muda</strong> zilizotupwa bila kuandikwa.',
                        '<strong>Bidhaa zilizopelekwa nyumbani</strong> bila kurekodiwa.',
                        '<strong>Mauzo ambayo hakuna aliyeyaingiza,</strong> mara nyingi saa ya wateja wengi.',
                        '<strong>Mizigo pungufu</strong> ambayo hakuna aliyeihesabu mlangoni.',
                        '<strong>Wizi.</strong> Unaweza kuutambua tu baada ya hayo manne mengine kurekodiwa.',
                    ] },
                    'Hesabu bidhaa chache kila wiki badala ya zote mara moja kwa mwaka. Utapata sababu wakati watu bado wanakumbuka.',
                ]],
                ['Jinsi Duka Close inavyosaidia', [
                    'Kila mauzo hupunguza stoki na kila mzigo huiongeza. Unauza kwa kipande, kilo au lita, na unaweza kupokea kwa gunia au katoni. Unaweka kiwango cha kuagiza kwa kila bidhaa, na orodha ya stoki inayokaribia kuisha inakuambia cha kununua. Bidhaa zilizoharibika, kuisha muda au kupotea hurekodiwa kwa sababu.',
                    'Inakokotoa wastani wa gharama ya kila bidhaa kutokana na ulicholipa, kwa hivyo mwenye duka anaona makadirio ya faida, na makeshia hawayaoni. Bidhaa zinaweza kuletwa kutoka kwenye spreadsheet, na kila duka lina stoki yake.',
                ]],
            ],
            faq: [
                ['Je, ninaweza kuleta stoki yangu kutoka Excel?', 'Ndiyo. Hifadhi orodha yako kama faili ya CSV na uilete. Duka Close hukagua faili kwanza na kukuambia cha kurekebisha kabla ya chochote kuhifadhiwa.'],
                ['Je, inasoma barcode?', 'Hapana. Unatafuta bidhaa kwa kuandika sehemu ya jina lake.'],
                ['Je, ninaweza kusimamia stoki ya zaidi ya duka moja?', 'Ndiyo. Kila duka lina stoki, bei na viwango vyake vya kuagiza, na mwenye duka anayaona yote.'],
            ],
        },

        cash: {
            nav: 'Kulinganisha pesa taslimu na M-Pesa',
            card: 'Hesabu ya jioni, hatua kwa hatua, na cha kukagua pesa zikipungua.',
            metaTitle: 'Jinsi ya kulinganisha pesa na M-Pesa dukani | Duka Close',
            description: 'Jinsi ya kufunga siku ya duka lako: kokotoa pesa zinazopaswa kuwa kwenye droo, tenganisha M-Pesa, na ujue kwa nini pesa zimepungua. Pamoja na mfano.',
            title: 'Jinsi ya kulinganisha pesa taslimu na M-Pesa mwisho wa siku',
            lead: 'Inachukua dakika kumi, na ndiyo tabia bora zaidi ambayo duka linaweza kuwa nayo. Hii hapa hesabu, pamoja na mfano unaoweza kunakili kwenye daftari usiku huu.',
            shotAlt: 'Skrini ya kufunga siku katika Duka Close: KSh 3,673 zinatarajiwa kwenye droo, KSh 3,623 zimehesabiwa, pungufu kwa KSh 50.',
            sections: [
                ['Tenganisha droo na simu', [
                    'Pesa taslimu hukaguliwa kwa kuhesabu droo. M-Pesa hukaguliwa kwa ujumbe wa Pochi au Till yako. Ukizijumlisha pamoja, kosa la moja hujificha ndani ya nyingine. Kwa hivyo fanya ukaguzi mara mbili tofauti.',
                ]],
                ['Hesabu ya droo', [
                    { ol: [
                        'Anza na <strong>pesa za kuanzia</strong>: pesa taslimu zilizokuwa kwenye droo asubuhi.',
                        'Ongeza <strong>mauzo ya pesa taslimu</strong>.',
                        'Ongeza <strong>madeni yaliyolipwa kwa pesa taslimu</strong> leo, na pesa nyingine yoyote uliyoweka.',
                        'Toa <strong>pesa taslimu zilizolipwa</strong>: wasambazaji, usafiri, mishahara, au pesa ulizojichukulia.',
                        'Toa <strong>pesa taslimu zilizorudishiwa wateja</strong>.',
                    ] },
                    'Kinachobaki ni pesa taslimu <strong>zinazopaswa</strong> kuwepo. Sasa hesabu droo. Hesabu kabla ya kuangalia jibu, ili nambari unayoitaka isikuongoze.',
                ]],
                ['Mfano', [
                    { ul: [
                        'Pesa za kuanzia: KSh 2,000',
                        'Mauzo ya pesa taslimu: + KSh 14,500',
                        'Madeni yaliyolipwa kwa pesa taslimu: + KSh 1,200',
                        'Msambazaji wa mkate aliyelipwa taslimu: − KSh 3,000',
                        'Usafiri: − KSh 200',
                        '<strong>Zinazopaswa kuwa kwenye droo: KSh 14,500</strong>',
                        'Zilizohesabiwa: KSh 14,450',
                        '<strong>Pungufu kwa KSh 50</strong>',
                    ] },
                ]],
                ['Ukaguzi wa M-Pesa', [
                    'Jumlisha mauzo na malipo ya madeni uliyorekodi kama Pochi au Till, kisha ulinganishe na pesa zilizoingia kwenye laini hiyo leo. Tafuta malipo yaliyotumwa kwa nambari isiyo sahihi, yaliyotumwa kwa laini yako ya binafsi, na mauzo yaliyoandikwa kama pesa taslimu ambayo kwa kweli yalikuwa M-Pesa.',
                ]],
                ['Zisipolingana', [
                    { ul: [
                        '<strong>Hesabu tena,</strong> na umwache mtu mwingine ahesabu.',
                        '<strong>Tafuta mauzo yaliyorekodiwa kwa njia isiyo sahihi.</strong> Kama pesa taslimu zimepungua na M-Pesa imezidi kwa kiasi hicho hicho, karibu kila mara hiyo ndiyo sababu.',
                        '<strong>Uliza kuhusu malipo madogo:</strong> maji, boda, chenji aliyopewa jirani.',
                        '<strong>Kagua chenji iliyotolewa</strong> kwa noti kubwa.',
                        '<strong>Andika tofauti</strong> hata kama huwezi kuieleza. Siku moja pungufu ni kosa. Upungufu ule ule kila Jumanne ni mtindo.',
                    ] },
                ]],
                ['Acha programu ifanye hesabu', [
                    'Duka Close inakokotoa pesa zinazotarajiwa kutokana na rekodi za siku. Keshia wako anahesabu kwanza na kuona jibu baadaye. Droo iliyopungua au kuzidi inahitaji maelezo kabla siku haijafungwa, na siku iliyofungwa haiwezi kubadilishwa. Pesa zilizopokelewa kwa Pochi na Till zinaonyeshwa kando, ili uzilinganishe na simu yako.',
                ]],
            ],
            faq: [
                ['Pesa za kuanzia ni nini?', 'Ni pesa taslimu zinazoachwa kwenye droo mwanzo wa siku ili uweze kutoa chenji. Ziandike kabla ya mauzo ya kwanza.'],
                ['Je, keshia anapaswa kulipia upungufu?', 'Tafuta sababu kwanza. Upungufu mwingi ni makosa ya kurekodi. Kubalianeni kanuni iliyo wazi na keshia wako kabla halijatokea, si siku yenyewe.'],
                ['Je, Duka Close husoma ujumbe wangu wa M-Pesa?', 'Hapana. Haijaunganishwa na laini yako ya M-Pesa. Inaonyesha kilichorekodiwa, nawe unalinganisha na simu yako.'],
            ],
        },
    },
}
