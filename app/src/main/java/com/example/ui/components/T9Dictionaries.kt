package com.example.ui.components

/**
 * High-frequency offline T9 predictive word dictionaries for EN, TR, DE, ES, and FR.
 * Words are ordered roughly by conversational/everyday priority so the most common
 * words rank first when multiple words share the same T9 digit sequence.
 */
internal object T9Dictionaries {

    val EN_WORDS: List<String> = """
        the be to of and a in that have i it for not on with he as you do at
        this but his by from they we say her she or an will my one all would there their what
        so up out if about who get which go me when make can like time no just him know take
        people into year your good some could them see other than then now look only come its over think
        also back after use two how our work first well way even new want because any these give day
        most us are was were been has had did does doing done going got getting said says told tell
        hi hey hello thanks thank please sorry yes yeah yep nope sure ok okay fine great nice cool
        awesome amazing perfect wonderful love loved loving hate hated really very much many more less
        here there where why am is been being should might must may need needed want wanted
        home house room bed kitchen door window wall floor table chair desk lamp light dark
        open close closed exit enter back next prev previous skip fast slow pause play stop mute
        volume sound audio video music song songs movie movies film show series episode game games
        start started stop stopped save saved load loaded send sent receive received search find found
        up down left right center middle top bottom front side corner edge full half small big large
        menu settings option options config profile account login logout sign password pin code key
        display screen monitor brightness contrast color theme mode night day auto manual lock unlock
        phone watch tablet desktop laptop computer pc mac server client host port ip url web site
        page tab browser chrome firefox edge safari app apps file files folder copy paste cut undo redo
        delete remove clear reset refresh reload update upgrade install uninstall run launch kill
        connect connected disconnect pair paired link dock hub bridge network wifi bluetooth cable usb
        stream streaming mirror cast remote control keyboard mouse trackpad touchpad gamepad controller
        click tap press hold drag drop scroll zoom swipe pinch type text message chat mail email call
        ring voice mic microphone speaker speakers headphone headphones earbud earbuds tv radio
        youtube netflix spotify twitch steam discord reddit github google gmail maps drive photos
        today tonight tomorrow yesterday morning afternoon evening midnight noon week weekend month
        minute minutes second seconds hour hours clock alarm timer calendar date schedule meeting
        monday tuesday wednesday thursday friday saturday sunday
        january february march april may june july august september october november december
        zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen
        sixteen seventeen eighteen nineteen twenty thirty forty fifty sixty seventy eighty ninety hundred
        thousand million first second third fourth fifth last final single double triple
        man woman boy girl child kid kids baby person friend friends family mom mother dad father
        brother sister son daughter wife husband partner team group boss teacher student doctor
        name word letter number line list note notes book books story news paper card photo picture
        image camera shot record live studio edit build test check fix bug issue error warning status
        ready wait waiting hurry busy free available online offline active idle sleep wake awake
        battery power charge charging charger plug unplug energy heat hot cold warm cool fresh
        weather sun sunny rain rainy snow wind cloud cloudy sky star stars moon earth world city
        town street road way place park shop store market cafe bar restaurant hotel airport station
        car bus train bike plane flight trip travel drive walk run jump sit stand move stay leave
        eat eating ate food breakfast lunch dinner snack coffee tea water milk juice beer wine bread
        pizza burger pasta rice chicken meat fish salad fruit apple banana orange cake sugar salt
        money cash card pay paid price cost cheap expensive buy bought sell sold order delivery
        happy sad angry tired sick hurt fine better best worse worst fun funny boring crazy weird
        easy hard simple complex quick short long tall high low deep wide near far early late old young
        clean dirty dry wet soft hard smooth sharp bright dim loud quiet silent empty full heavy light
        true false right wrong real fake same different similar special normal regular common rare
        red blue green yellow orange purple pink brown black white gray grey gold silver
        ask asked answer answered question problem solution idea plan goal task job project
        read reading write writing watch watching listen listening speak speaking talk talking
        hear heard feel felt feeling seem try tried trying keep kept let put set bring brought
        buy sell pay meet met leave left stay stayed live lived die died win won lose lost
        play playing work working study studying learn learning teach teaching help helping
        give giving take taking show showing turn turning change changing move moving hold holding
        follow stop create build break fix push pull open close start finish begin end continue
        remember forget understand agree disagree decide choose pick select check verify confirm
        cancel accept reject allow deny enable disable toggle switch swap share sync backup restore
        actually basically definitely probably maybe perhaps almost already always never often
        sometimes usually suddenly quickly slowly quietly carefully easily clearly simply exactly
        especially however although though while during since until before between among through
        across around behind beside inside outside above below under against toward without within
        everyone everybody someone somebody anyone anybody nobody nothing everything something anything
        myself yourself himself herself itself ourselves themselves another each every either neither
        both several few enough plenty extra whole entire main major minor total average
        welcome goodbye bye goodnight congrats congratulations cheers bro dude buddy mate pal
        lol haha omg btw idk tbh imo asap fyi pls thx nvm brb gtg ttyl
        weather traffic battery storage memory cpu gpu ram disk cloud sync local remote wireless
        input output signal latency fps bitrate resolution quality audio video subtitle captions
        channel playlist queue shuffle repeat forward rewind record screenshot capture clip
        terminal shell command script server docker linux windows android ios wear watch
        sorry excuse pardon thanks welcome appreciate glad proud excited nervous worried calm
        sleepy hungry thirsty full bored curious surprised amazed confused lost stuck broken
    """.trimIndent().split(Regex("\\s+")).distinct()

    val TR_WORDS: List<String> = """
        bir ve bu da de için ile ne var yok ama çok daha en gibi kadar
        ben sen o biz siz onlar benim senin onun bizim sizin onların bana sana ona bize size
        evet hayır tamam olur olmaz peki lütfen teşekkür teşekkürler sağol rica ederim pardon özür
        merhaba selam naber nasılsın nasılsınız iyiyim iyisin iyi günaydın akşamlar geceler hoşgeldin
        görüşürüz hoşçakal bay bayım kendinize dikkat et edin kolay gelsin afiyet olsun geçmiş olsun
        ne haber neredesin nerede nereye nereden ne zaman nasıl neden niye niçin kim kimi kimin hangi kaç
        şimdi hemen sonra önce bugün yarın dün akşam sabah öğle gece haftasonu hafta ay yıl saat dakika saniye
        burada orada şurada içeri dışarı yukarı aşağı ileri geri sağ sol orta yan ön arka üst alt
        ev evde eve evden iş işte işe işten okul okulda okula yol yolda yola dışarıda içeride arabada
        aç kapat başlat durdur oynat duraklat devam geç atla geri ileri tekrar yenile güncelle yükle indir
        ses sessiz artır azalt kıs yükselt müzik şarkı video film dizi bölüm oyun yayın canlı kayıt
        ekran parlaklık ayar ayarlar menü giriş çıkış kaydet sil temizle gönder al paylaş kopyala yapıştır
        ara bul bağlan kes eşleştir seç onayla iptal bekle bırak tut bas tıkla kaydır yakınlaştır uzaklaştır
        telefon saat tablet bilgisayar masaüstü dizüstü sunucu cihaz ekran klavye fare kumanda dokunmatik
        tarayıcı uygulama uygulamalar dosya dosyalar klasör pencere sekme sayfa adres bağlantı link dock merkez
        internet wifi bluetooth ağ kablosuz kablo şarj pil güç uyku uyandır kilitle aç kilit
        youtube netflix spotify twitch steam discord whatsapp instagram telegram twitter google chrome terminal
        yapıyorum yaptım yapacağım yapar yapma yapalım yapabilir yapabilirim yapamıyorum
        geliyorum geldim geleceğim gelir gelme gelelim gelebilirim gelmiyor geldi
        gidiyorum gittim gideceğim gider gitme gidelim gidebilirim gidiyor gitti
        biliyorum bildim bilmiyorum bilir bilirim bilemiyorum bilmiyordum
        istiyorum istedim istemiyorum ister isterim istemem istersen istersin
        oluyor oldu olacak olur olmaz olabilir olamaz olmuş olsaydı olsun
        ediyorum ettim edeceğim eder ettim ediyoruz edelim edebilirim
        bakıyorum baktım bakacağım bak bakma bakalım bakabilir misin
        görüyorum gördüm göreceğim gör görmedim görmüyorum görüşelim
        alıyorum aldım alacağım al alma alalım alabilirim alıyor
        veriyorum verdim vereceğim ver verme verelim verebilir misin
        diyorum dedim diyeceğim de deme dedin dedi diyorlar
        yazıyorum yazdım yazacağım yaz yazma yazalım yazıyor
        arıyorum aradım arayacağım ara arama arıyor ararsın
        bekliyorum bekledim bekleyeceğim bekle bekleme bekliyor
        çalışıyorum çalıştım çalışacağım çalış çalışıyor çalışmıyor
        okuyorum okudum okuyacağım oku okuyor
        izliyorum izledim izleyeceğim izle izliyor
        dinliyorum dinledim dinleyeceğim dinle dinliyor
        oynuyorum oynadım oynayacağım oyna oynuyor
        uyuyorum uyudum uyuyacağım uyu uyuyor uykum geldi
        yiyorum yedim yiyeceğim ye yiyor yemek
        içiyorum içtim içeceğim iç içiyor su çay kahve
        seviyorum sevdim seveceğim sev seviyor sevmiyorum
        özledim özlüyorum üzüldüm sevindim şaşırdım korktum kızdım yoruldum sıkıldım
        çıktım çıkıyorum çıkacağım çık gir girdim giriyorum gireceğim
        kaldım kalıyorum kalacağım kal geçtim geçiyorum geçeceğim geç
        döndüm dönüyorum döneceğim dön bitti bitiyor bitecek bitirdim
        başladı başlıyor başlayacak açıldı açılıyor kapandı kapanıyor
        değil değilim değilsin değildir değiller mi mı mu mü
        mısın misin musun müsün muyum miyim mıyım mısınız misiniz
        var mı yok mu nedir kimdir nerededir nasıldır niçindir
        bence sence onca galiba sanırım belki kesinlikle gerçekten mutlaka aslında zaten henüz hala artık
        çünkü eğer fakat ancak yalnız sadece birlikte beraber tekrar yeniden sürekli bazen sık sık nadiren
        herkes kimse hiçbir hiç biri birisi bir şey her şey hiçbir şey biraz birkaç fazla eksik yeterli
        lazım gerek gerekli gereksiz mümkün imkansız önemli önemsiz acil normal basit kolay zor
        güzel harika süper mükemmel muhteşem tatlı hoş şahane fena kötü berbat garip ilginç komik eğlenceli
        hızlı yavaş yüksek düşük büyük küçük uzun kısa geniş dar eski yeni genç yaşlı sıcak soğuk ılık serin
        karanlık aydınlık açık kapalı dolu boş temiz kirli ucuz pahalı doğru yanlış gerçek sahte aynı farklı
        mutlu mutsuz üzgün sinirli yorgun hasta sağlam aç tok uykulu hazır meşgul müsait serbest
        aşkım canım hayatım tatlım bebeğim dostum kanka kardeşim hocam abi abla anne baba dede nine
        arkadaş arkadaşlar aile eş sevgili çocuk çocuklar bebek insan insanlar kişi adam kadın kız erkek
        pazartesi salı çarşamba perşembe cuma cumartesi pazar
        ocak şubat mart nisan mayıs haziran temmuz ağustos eylül ekim kasım aralık
        sıfır bir iki üç dört beş altı yedi sekiz dokuz on yirmi otuz kırk elli altmış yetmiş seksen doksan yüz bin
        kırmızı mavi yeşil sarı turuncu mor pembe siyah beyaz gri kahverengi lacivert
        kahvaltı öğle akşam yemeği ekmek peynir zeytin yumurta çorba pilav makarna tavuk et balık salata
        pizza burger döner kebap lahmacun börek simit poğaça pasta tatlı meyve elma muz portakal çilek
        hava güneş yağmur kar rüzgar bulut soğuk sıcak deniz sahil dağ park bahçe sokak cadde şehir ülke
        araba otobüs metro tramvay tren uçak taksi bisiklet motor trafik durak istasyon havaalanı otel
        para kart nakit fiyat hesap fatura ödeme sipariş kargo teslimat mağaza market kafe restoran
        soru cevap sorun çözüm fikir plan hedef proje görev rapor not defter kitap kalem masa sandalye
        oda salon mutfak banyo yatak kapı pencere ışık lamba priz anahtar çanta cüzdan gözlük kıyafet
        bilgi yardım destek kontrol test hata uyarı durum aktif pasif canlı çevrimiçi çevrimdışı
        kusura bakma sorun değil önemli değil merak etme boşver fark etmez eline sağlık çok teşekkür
        haber ver yazarsın ararsın görüşmek üzere iyi çalışmalar iyi yolculuklar iyi tatiller
        sabahleyin akşamüstü geceleyin öğleden sonra birazdan az önce demin geçen hafta gelecek hafta
        ekran görüntüsü ses seviyesi alt yazı kanal liste oynatma sırası karıştır tekrarla
        bağlantı kuruldu kesildi bekleniyor hazırlandı tamamlandı başarısız tekrar dene
    """.trimIndent().split(Regex("\\s+")).distinct()

    val DE_WORDS: List<String> = """
        der die das und ist in zu den von mit sich des auf für im dem nicht ein eine als auch
        es an werden aus er hat dass sie nach wird bei einer um am sind noch wie einem über einen
        so zum war haben nur oder aber vor zur bis mehr durch man sein wurde sei pro
        ich du wir ihr sie mir dir uns euch mein dein sein unser euer mich dich ihn
        hallo hi hey danke bitte ja nein okay ok gut sehr super toll klasse perfekt wunderbar
        entschuldigung sorry guten morgen tag abend nacht willkommen tschüss ciao bis bald später
        öffnen schließen starten stopp stoppen pause weiter zurück vor menü suche suchen finden
        ton laut leise stumm musik lied video film serie spiel spiele bildschirm anzeige helligkeit
        einstellungen option profil konto anmelden abmelden passwort pin code schlüssel
        speichern löschen entfernen leeren senden empfangen kopieren einfügen ausschneiden
        klicken tippen drücken halten ziehen scrollen zoomen wischen text nachricht chat mail anruf
        telefon handy uhr tablet rechner laptop computer server client host port url web seite tab
        browser chrome firefox app apps datei ordner fenster akku batterie strom laden ladegerät
        verbinden verbunden trennen koppeln netzwerk wlan bluetooth kabel usb stream spiegeln
        fernbedienung steuerung tastatur maus trackpad gamepad controller mikrofon lautsprecher kopfhörer
        heute abend morgen gestern früh mittag nacht woche wochenende monat jahr zeit uhrzeit termin
        montag dienstag mittwoch donnerstag freitag samstag sonntag
        null eins zwei drei vier fünf sechs sieben acht neun zehn zwanzig dreißig fünfzig hundert
        hier dort da wo wohin woher wann warum wieso wie wer was welche welcher welches
        jetzt gleich sofort später bald immer nie oft manchmal meistens schon noch wieder erneut
        schnell langsam hoch tief runter links rechts oben unten mitte vorne hinten innen außen
        groß klein lang kurz breit schmal alt neu jung warm kalt heiß kühl hell dunkel laut ruhig
        gut besser beste schlecht richtig falsch wahr echt gleich anders einfach schwer leicht klar
        glücklich traurig müde krank hungrig durstig fertig bereit frei beschäftigt online offline
        liebe schatz freund freunde familie mama mutter papa vater bruder schwester kind kinder
        haus wohnung zimmer küche bett tisch stuhl tür fenster licht arbeit schule büro weg straße
        stadt land park laden markt kaffee tee wasser milch bier wein brot essen frühstück mittagessen
        abendessen pizza burger nudeln reis fleisch fisch salat obst apfel banane kuchen zucker salz
        auto bus bahn zug flugzeug fahrrad fahrt reise urlaub hotel bahnhof flughafen wetter sonne regen
        schnee wind wolke geld karte preis teuer billig kaufen verkaufen zahlen bestellen lieferung
        machen mache gemacht gehen gehe gegangen kommen komme gekommen sehen sehe gesehen wissen weiß
        wollen will können kann müssen muss sollen soll dürfen darf mögen mag bleiben bleibe
        nehmen nehme geben gebe sagen sage fragen frage antworten denken denke glauben glaube
        warten warte helfen hilfe arbeiten arbeite lernen lerne lesen lese schreiben schreibe hören höre
        schauen schaue spielen spiele schlafen schlafe essen esse trinken trinke fahren fahre
        youtube netflix spotify twitch steam discord google gmail maps terminal dock link hub
        vielleicht bestimmt sicher wirklich eigentlich natürlich genau einfach direkt zusammen allein
        alles nichts etwas jemand niemand jeder alle viele wenige genug mehr weniger ganz voll leer
    """.trimIndent().split(Regex("\\s+")).distinct()

    val ES_WORDS: List<String> = """
        el la los las un una unos unas y o pero porque si de del a en con por para sin sobre entre
        que quien cual donde cuando como cuanto yo tú él ella nosotros vosotros ellos ellas me te se nos
        mi tu su nuestro vuestro este esta estos estas ese esa eso aquel aquella es son era fue ser
        estar estoy estás está estamos están tengo tienes tiene tenemos tienen hacer hago hace hacemos
        ir voy vas va vamos van ver veo ves ve vemos dar doy da decir digo dice poder puedo puede
        querer quiero quiere saber sé sabe poner pongo salir salgo venir vengo llegar pasar quedar
        hola buenas gracias por favor sí no vale ok bueno bien genial perfecto excelente increíble
        perdón disculpa lo siento buenos días tardes noches adiós chao hasta luego pronto mañana
        abrir cerrar iniciar empezar parar detener pausa reproducir siguiente anterior atrás volver
        menú buscar encontrar ver mostrar ocultar guardar borrar eliminar limpiar enviar recibir
        volumen sonido audio silencio música canción vídeo película serie juego juegos pantalla brillo
        ajustes opciones perfil cuenta entrar salir contraseña pin código clave bloquear desbloquear
        copiar pegar cortar deshacer rehacer clic tocar pulsar mantener arrastrar desplazar zoom escribir
        texto mensaje chat correo llamada voz micrófono altavoz auriculares tele televisión radio
        teléfono móvil reloj tableta ordenador portátil pc servidor cliente red wifi bluetooth cable usb
        conectar conectado desconectar emparejar enlazar enlace transmisión espejo remoto control
        teclado ratón mando navegador chrome app aplicación archivo carpeta ventana pestaña página web
        batería energía carga cargador encender apagar reiniciar dormir despertar modo noche día oscuro claro
        hoy anoche mañana ayer ahora luego después antes pronto tarde temprano siempre nunca a veces
        lunes martes miércoles jueves viernes sábado domingo
        cero uno dos tres cuatro cinco seis siete ocho nueve diez veinte treinta cuarenta cincuenta cien
        aquí ahí allí allá arriba abajo izquierda derecha centro medio dentro fuera cerca lejos
        rápido lento alto bajo grande pequeño largo corto nuevo viejo joven caliente frío cálido fresco
        fácil difícil simple complejo caro barato rico pobre lleno vacío limpio sucio verdadero falso
        feliz contento triste cansado enfermo ocupado libre listo preparado activo inactivo seguro
        amor cariño amigo amigos amiga familia mamá madre papá padre hermano hermana hijo hija niño
        casa piso habitación cuarto cocina cama mesa silla puerta ventana luz trabajo oficina escuela
        calle camino plaza parque tienda mercado café bar restaurante hotel estación aeropuerto ciudad
        coche auto bus autobús tren metro avión bici viaje conducir caminar correr comer beber dormir
        desayuno comida almuerzo cena agua café té leche zumo cerveza vino pan pizza pasta arroz pollo
        carne pescado ensalada fruta manzana plátano naranja tarta azúcar sal dinero tarjeta pagar precio
        tiempo clima sol lluvia nieve viento nube cielo mar playa montaña ayuda pregunta respuesta idea
        problema solución plan tarea proyecto nota libro foto imagen cámara grabar directo canal lista
        youtube netflix spotify twitch steam discord google gmail maps terminal dock link hub
        todo nada algo alguien nadie cada mucho poco bastante demasiado más menos muy tan solo también
        tampoco todavía aún ya casi quizás tal vez seguro claro verdad mentira igual diferente especial
        esperar espera llamo escribo mando voy vengo llego salgo entro miro escucho juego trabajo estudio
    """.trimIndent().split(Regex("\\s+")).distinct()

    val FR_WORDS: List<String> = """
        le la les un une des du de au aux et ou mais donc car ni que qui quoi dont où quand comment
        pourquoi je tu il elle on nous vous ils elles me te se lui leur moi toi nous vous mon ma mes
        ton ta tes son sa ses notre nos votre vos ce cette ces cet dans sur sous avec sans pour par
        chez vers entre pendant depuis avant après est sont était été être ai as a avons avez ont avoir
        suis es sommes êtes fais fait faire vais vas va allons allez vont aller peux peut pouvoir veux
        veut vouloir dois doit devoir sais sait savoir vois voit voir dis dit dire prends prend prendre
        viens vient venir mets met mettre donne donne donner parle parler aime aimer pense penser
        bonjour salut coucou merci oui non accord ok bon bien super génial parfait top bravo
        pardon désolé excuse bonsoir bonne journée soirée nuit au revoir adieu à bientôt à demain
        ouvrir fermer démarrer lancer arrêter stop pause lire lecture suivant précédent retour menu
        chercher trouver voir afficher masquer enregistrer sauvegarder effacer supprimer vider envoyer
        recevoir copier coller couper annuler refaire cliquer appuyer glisser défiler zoomer écrire
        volume son audio muet silence musique chanson vidéo film série jeu jeux écran luminosité
        paramètres réglages options profil compte connexion déconnexion mot passe pin code clé
        téléphone portable montre tablette ordinateur pc serveur client réseau wifi bluetooth câble usb
        connecter connecté déconnecter associer lien partage diffuser miroir distant contrôle commande
        clavier souris manette navigateur chrome application appli fichier dossier fenêtre onglet page
        batterie énergie charger chargeur allumer éteindre redémarrer veille réveiller verrouiller mode
        aujourd demain hier matin midi soir nuit maintenant bientôt tard tôt toujours jamais parfois
        lundi mardi mercredi jeudi vendredi samedi dimanche
        zéro un deux trois quatre cinq six sept huit neuf dix vingt trente quarante cinquante cent
        ici là ailleurs haut bas gauche droite milieu centre dedans dehors devant derrière près loin
        rapide lent grand petit long court gros mince vieux neuf nouveau jeune chaud froid frais doux
        facile difficile simple cher pas cher vrai faux juste bon mauvais plein vide propre sale clair
        sombre heureux content triste fatigué malade prêt libre occupé actif calme sûr certain
        amour chéri ami amis amie famille maman mère papa père frère sœur enfant enfants bébé gens
        maison appartement chambre salon cuisine lit table chaise porte fenêtre lumière travail bureau
        école rue route parc magasin marché café bar restaurant hôtel gare aéroport ville pays monde
        voiture bus métro train avion vélo voyage conduire marcher courir manger boire dormir travailler
        petit déjeuner dîner eau café thé lait jus bière vin pain pizza pâtes riz poulet viande poisson
        salade fruit pomme banane orange gâteau sucre sel argent carte payer prix commande livraison
        temps météo soleil pluie neige vent nuage ciel mer plage montagne aide question réponse idée
        problème solution plan projet note livre photo image caméra enregistrer direct chaîne liste
        youtube netflix spotify twitch steam discord google gmail maps terminal dock link hub
        tout rien quelque chose quelqu personne chaque beaucoup peu assez trop plus moins très aussi
        encore déjà presque peut être sûrement vraiment exactement ensemble seul même autre différent
        attends attendre appelle appeler envoie regarde regarder écoute écouter joue jouer rentre rentrer
    """.trimIndent().split(Regex("\\s+")).distinct()
}
