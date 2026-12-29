package voices;

import static voices.Main.make;

/**
 * What every creature sounds like. The first word of a name is the creature, the second the sound, both as in
 * {@code src/main/sounds/<creature>.json}. Sounds that aren't a voice (stone, chains, water) are still borrowed from the game.
 *
 * <p>How loud: measured from the game's own mobs, whose idle sounds lie around -20, being hurt at -14, a ravager's roar at -10.
 */
final class Recipes {
    private static final double IDLE = -20, HURT = -14, DEATH = -13, WARNING = -12, BOSS = -10;

    static void all() {
        binders();
        emberwolf();
        razorback();
        rimehare();
        rattlequill();
        quarrymole();
        anvilback();
        leadtoad();
        mendingStag();
        mockmonkey();
        kitefox();
        stormheron();
        goldwing();
        hushmoth();
        curses();
        oldCinder();
        longThunder();
        grandmotherShell();
        theQuietOne();
        shared();
        riptail();
        gravemare();
        fatherFathom();
        slowWinter();
        nineSwords();
        hundredhide();
        lavaLizard();
        rockBeetle();
        penguin();
        newt();
        iceBear();
        owl();
        bat();
        webSpider();
        scorpion();
        switchtail();
        dartfrog();
        squid();
    }

    /** People in iron masks. They mumble words nobody understands, and every breath rings against the iron. */
    private static void binders() {
        make("binder/ambient", 5, IDLE + 1, t -> t.voice(1.1).pitch(t.pick("0:98 .3:112 .6:90 1:78", "0:88 .5:84 .8:104 1:92", "0:104 .4:86 1:80"))
            .mouth(1.08, t.pick("moamueom", "uomeam", "maoum", "oemuomam", "umaem")).tense(.6).breath(".5").unsteady(.03)
            .loud(t.pick("0:0 .06:1 .18:.25 .26:.9 .42:.3 .5:.8 .7:.5 1:0", "0:0 .1:.8 .3:.7 .38:.1 .48:1 .7:.6 .78:.2 .86:.5 1:0", "0:0 .08:1 .35:.6 .5:.05 .6:.9 1:0"))
            .sound().add(t.about(.25), .35, consonant(t)).add(t.about(.55), .45, consonant(t)).mask(.8));
        make("binder/hurt", 3, HURT, t -> t.voice(.42).pitch("0:170 .15:195 1:110").mouth(1.08, t.pick("uAo", "oau", "eAm")).tense(.75).breath(".5").growl(.25)
            .loud("0:0 .04:1 .5:.6 1:0").sound().mask(.8).add(0, .25, t.ring(.35, 640, "1 2.31 3.9 5.2")));
        make("binder/death", 2, DEATH, t -> t.voice(1.3).pitch("0:180 .15:165 .6:95 1:62").mouth(1.1, t.pick("Aaoum", "oaeum")).tense(.55).breath("0:.4 .6:.8 1:1.6").growl(.35).unsteady(.06)
            .loud("0:0 .03:1 .4:.7 .8:.25 1:0").sound().mask(.8).add(.95, .5, t.thud(.35, 70)).add(1.0, .3, t.ring(.6, 520, "1 1.83 2.9 4.4")));
        // The Keymaster is one of them, but a head taller: a deeper throat, and slow words.
        make("keymaster/ambient", 3, IDLE + 1, t -> t.voice(1.3).pitch(t.pick("0:66 .4:72 1:54", "0:60 .6:56 .8:68 1:60")).mouth(1.4, t.pick("omuam", "muoam", "uoem")).tense(.5).breath(".5").growl(.3)
            .loud("0:0 .1:1 .35:.4 .5:.9 .75:.5 1:0").sound().add(t.about(.5), .4, consonant(t)).mask(1).add(.3, .3, keys(t, 5)).add(.9, .2, keys(t, 4)));
        make("keymaster/hurt", 3, HURT + 1, t -> t.voice(.5).pitch("0:105 .2:120 1:68").mouth(1.4, t.pick("oau", "uAo", "aom")).tense(.8).breath(".5").growl(.45)
            .loud("0:0 .04:1 .5:.6 1:0").sound().mask(1).add(.02, .4, keys(t, 4)));
        make("keymaster/death", 1, DEATH + 1, t -> t.voice(2.0).pitch("0:110 .2:100 .6:62 1:42").mouth(1.45, "Aaoum").tense(.6).breath("0:.4 .6:.8 1:1.8").growl(.5).unsteady(.06)
            .loud("0:0 .03:1 .45:.7 .8:.3 1:0").sound().mask(1).add(1.5, .6, t.thud(.5, 52)).add(1.55, .5, keys(t, 12)));
        make("binder/ink_shot", 2, HURT - 2, t -> t.noise(.32, "0:500 .25:2600 1:900", 3, "0:0 .08:1 .5:.5 1:0").add(.05, .5, bubbles(t, .25, 700)));
        make("binder/blot", 2, HURT - 1, t -> bubbles(t, .8, 260).add(0, .5, t.noise(.8, "0:300 .5:700 1:250", 2, "0:0 .15:1 1:0")));
    }

    /** A t, k or s between two vowels: what makes a hum into speech. */
    private static Sound consonant(Take t) {
        return t.noise(t.pick(.03, .09), "" + t.about(t.pick(3800, 1900, 2700)), 1.6, "0:0 .15:1 1:0");
    }

    private static Sound keys(Take t, int count) {
        Sound all = t.silence(.1);
        for (int i = 0; i < count; i++) all.add(t.about(i * .055 + .001), t.about(.6), t.ring(.28, t.about(2900 + i % 3 * 520), "1 1.52 2.37 3.1"));
        return all;
    }

    /** Drops of ink that swell and burst: short tones that jump up. */
    private static Sound bubbles(Take t, double seconds, double hertz) {
        Sound all = t.silence(seconds);
        for (double at = 0; at < seconds; at += t.about(.055)) {
            double low = t.about(hertz) * (at % .1 < .05 ? 1 : 1.4);
            all.add(at, t.about(.7), t.voice(.06).pitch("0:" + low + " 1:" + low * 2.1).tense(0).breath("0").mouth(.4, "u").loud("0:0 .2:1 1:0").sound());
        }
        return all;
    }

    /** A wolf with a fire inside: a rough throat, and embers that crackle in every breath. */
    private static void emberwolf() {
        make("emberwolf/ambient", 4, IDLE, t -> t.voice(t.number == 3 ? 1.1 : .9).pitch("0:62 .4:74 1:55").mouth(1.15, t.pick("mom", "umo", "mrm", "mum")).growl(.8).tense(.6).breath("1.1")
            .loud("0:0 .2:.8 .5:1 1:0").sound().add(.05, .5, t.snaps(.9, 22, 2600, "0:.3 .5:1 1:0")));
        make("emberwolf/hurt", 3, HURT, t -> t.voice(.38).pitch("0:380 .2:560 .5:420 1:240").mouth(.85, t.pick("eAo", "iAe", "eao")).growl(.4).tense(.7).breath(".5")
            .loud("0:0 .05:1 .5:.6 1:0").sound().add(0, .3, t.snaps(.25, 45, 3200, "0:1 1:0")));
        make("emberwolf/death", 2, DEATH, t -> t.voice(1.5).pitch("0:470 .15:520 .5:260 1:95").mouth(1, "Aaoum").growl(.4).tense(.5).breath("0:.4 .5:.8 1:2.5").unsteady(.05)
            .loud("0:0 .04:1 .45:.6 1:0").sound().add(.7, .5, t.noise(.9, "0:5200 1:1400", 1, "0:0 .2:1 1:0")).add(.6, .3, t.snaps(.9, 18, 2400, "0:1 1:.1")));
        make("emberwolf/growl", 2, WARNING, t -> t.voice(.85).pitch("0:72 .6:98 1:130").mouth(1.1, "mrrA").growl(1).tense(.85).breath(".7")
            .loud("0:0 .1:.6 .8:1 1:0").sound().drive(2.5).add(.1, .35, t.snaps(.65, 40, 3000, "0:.2 1:1")));
        make("emberwolf/snap", 2, HURT, t -> t.voice(.22).pitch("0:190 .4:240 1:120").mouth(1, "rAm").growl(.7).tense(.9).breath(".8").loud("0:.2 .3:1 1:0")
            .sound().add(.12, 1, t.noise(.05, "0:2600 1:900", 1.5, "0:1 .2:.5 1:0")).add(.13, .5, t.ring(.05, 1500, "1 1.7 2.6")));
        make("emberwolf/howl", 2, WARNING + 1, t -> t.voice(2.4).pitch("0:190 .12:330 .3:415 .7:400 1:230").mouth(1.05, "uoooou").growl(.12).tense(.45).breath(".25").unsteady(.012)
            .loud("0:0 .12:.7 .35:1 .75:.8 1:0").sound().echo(1, .5).add(.2, .12, t.snaps(2, 14, 2400, "0:.3 .4:1 1:0")));
        make("emberwolf/yelp", 3, HURT, t -> t.voice(.26).pitch("0:520 .25:930 1:380").mouth(.8, t.pick("iAe", "eAi", "ieA")).tense(.55).breath(".2").loud("0:0 .08:1 .5:.5 1:0").sound());
    }

    /** A boar as heavy as a cart: grunts that come from the belly, short and wet. */
    private static void razorback() {
        make("razorback/ambient", 4, IDLE, t -> t.voice(.34).pitch("0:48 .3:62 1:40").mouth(1.6, t.pick("umo", "mou", "uru", "omu")).growl(.9).tense(.8).breath("1.2").loud("0:0 .15:1 .6:.6 1:0")
            .sound().add(t.about(.42), .8, t.voice(.24).pitch("0:56 1:38").mouth(1.6, "um").growl(.9).tense(.8).breath("1.6").loud("0:0 .2:1 1:0").sound()));
        make("razorback/attack", 2, HURT, t -> t.voice(.4).pitch("0:80 .3:125 1:60").mouth(1.45, "oAo").growl(.9).tense(.95).breath(".8").loud("0:0 .1:1 .5:.7 1:0").sound().drive(2));
        make("razorback/hurt", 3, HURT, t -> t.voice(.45).pitch("0:210 .2:330 .6:240 1:110").mouth(1.3, t.pick("eAo", "Aeo", "eau")).growl(.8).tense(.95).breath(".5").unsteady(.07).loud("0:0 .05:1 .6:.6 1:0").sound().drive(1.8));
        make("razorback/death", 2, DEATH, t -> t.voice(1.5).pitch("0:300 .15:350 .4:170 .75:70 1:36").mouth(1.45, "eAoum").growl(.85).tense(.8).breath("0:.4 1:2").unsteady(.07)
            .loud("0:0 .03:1 .5:.7 .8:.4 1:0").sound().add(1.25, .8, t.thud(.45, 48)));
        make("razorback/charge", 2, WARNING, t -> t.voice(.95).pitch("0:75 .4:140 .8:230 1:160").mouth(1.5, "uoAAo").growl(1).tense(1).breath(".7").loud("0:0 .1:.6 .7:1 1:0").sound().drive(3));
        // The swords in a rare one knock against each other.
        make("razorback/swords", 2, WARNING, t -> {
            Sound all = t.silence(.05);
            for (int i = 0; i < 9; i++) all.add(t.about(i * .055 + .001), t.about(.6), t.ring(.4, t.about(900 + 170 * (i * 4 % 9)), "1 1.52 2.37 3.6"));
            return all;
        });
    }

    /** A porcupine: it grumbles through its nose, wails like a child when it is hurt, and shakes its hollow quills like dry reeds. */
    private static void rattlequill() {
        make("rattlequill/ambient", 4, IDLE, t -> t.voice(t.pick(.45, .7)).pitch(t.pick("0:130 .3:175 1:115", "0:160 .5:120 .7:170 1:125")).mouth(.85, t.pick("umu", "mom", "muam", "omu")).growl(.35).tense(.5).breath("1")
            .loud(t.pick("0:0 .15:1 .6:.6 1:0", "0:0 .1:1 .4:.2 .55:.9 1:0")).sound().add(t.about(.3), .25, t.snaps(.2, 40, 2600, "0:0 .3:1 1:0")));
        make("rattlequill/hurt", 3, HURT, t -> t.voice(.42).pitch("0:330 .2:470 .6:380 1:210").mouth(.8, t.pick("uAo", "oAu", "eAu")).growl(.45).tense(.8).breath(".6").unsteady(.05)
            .loud("0:0 .05:1 .6:.6 1:0").sound().add(.03, .5, quills(t, .3, 45)));
        make("rattlequill/death", 2, DEATH, t -> t.voice(1.2).pitch("0:480 .15:520 .5:300 1:130").mouth(.85, "uAoum").growl(.4).tense(.6).breath("0:.4 1:1.8").unsteady(.07)
            .loud("0:0 .04:1 .5:.6 1:0").sound().add(.75, .7, quills(t, .6, 30)));
        make("rattlequill/rattle", 3, WARNING, t -> quills(t, .95, 38).loud("0:.2 .5:.8 .9:1 1:0").add(.1, .3, t.voice(.7).pitch("0:85 1:120").mouth(1, "om").growl(.8).tense(.8).breath("1").loud("0:0 .6:1 1:0").sound()));
        make("rattlequill/call", 2, WARNING, t -> quills(t, 1.35, 26).loud("0:.3 .6:.7 .95:1 1:0").add(.05, .6, t.voice(1.25).pitch("0:190 .5:260 1:430").mouth(.85, "moAA").growl(.5).tense(.8).breath(".7").loud("0:0 .2:.5 .9:1 1:0").sound()));
    }

    /** Hollow quills that knock against each other. @param beats how often the tail goes to and fro in a second */
    private static Sound quills(Take t, double seconds, double beats) {
        Sound all = t.snaps(seconds, beats * 2, 3400, "0:1 1:1");
        for (double at = 0; at < seconds; at += 1 / t.about(beats)) all.add(at, t.about(.6), t.ring(.05, t.about(1500), "1 1.7 2.6"));
        return all;
    }
    /** Small lungs, thin cold air, and a tooth that chatters. Its body is a hare's, its breath a draught. */
    /** Far too deep for a hare: a wet snarl between its teeth, and a scream like a child's when it is hurt. */
    private static void rimehare() {
        make("rimehare/ambient", 4, IDLE, t -> t.voice(.7).pitch(t.pick("0:150 .4:190 1:120", "0:130 .6:170 1:140", "0:170 1:115")).mouth(.75, t.pick("rAr", "eAr", "rer")).growl(.9).tense(1).breath(".9")
            .loud("0:0 .15:.8 .5:1 1:0").sound().drive(1.8).add(.05, .3, t.snaps(.6, 14, 2600, "0:.3 .5:1 1:.2")));
        make("rimehare/hurt", 3, HURT, t -> t.voice(.36).pitch("0:620 .2:1080 .6:860 1:430").mouth(.55, t.pick("iAi", "eAe", "iAe")).tense(.95).breath(".6").growl(.6).loud("0:0 .05:1 .5:.6 1:0")
            .sound().drive(1.6).add(0, .3, t.ring(.25, 2700, "1 1.41 2.2")));
        make("rimehare/death", 2, DEATH, t -> t.voice(1.2).pitch("0:1150 .15:1300 .5:640 1:170").mouth(.6, "iAer").tense(.8).growl(.6).breath("0:.4 1:2").unsteady(.06).loud("0:0 .04:1 .5:.6 1:0")
            .sound().drive(1.5).add(.45, .4, t.ring(.7, 1900, "1 1.41 2.2 3.1")).add(.4, .3, t.snaps(.5, 30, 5200, "0:1 1:.1")));
        make("rimehare/kick", 2, HURT, t -> t.voice(.18).pitch("0:380 .4:620 1:320").mouth(.6, "eAe").tense(.9).breath(".8").growl(.8).loud("0:0 .1:1 1:0").sound().add(.07, .9, t.thud(.2, 85)));
        make("rimehare/bite", 2, HURT + 1, t -> t.voice(.2).pitch("0:210 1:320").mouth(.7, "rA").growl(.9).tense(1).breath(".9").loud("0:.3 .7:1 1:0").sound().drive(2)
            .add(.17, 1, t.ring(.05, 1500, "1 1.7 2.8")).add(.17, .9, t.thud(.08, 190)).add(.18, .5, t.snaps(.12, 70, 3200, "0:1 1:0")));
        make("rimehare/snarl", 2, WARNING, t -> t.voice(.62).pitch("0:140 .6:260 1:330").mouth(.8, "rAAe").growl(.95).tense(1).breath(".7").unsteady(.03).loud("0:0 .1:.7 .85:1 1:0").sound().drive(2.2));
    }

    /** Short tones one after the other, each jumping up and falling. */
    private static Sound chirps(Take t, int count, double each, double low, double high) {
        Sound all = t.silence(.05);
        for (int i = 0; i < count; i++) all.add(t.about(i * each * 1.7 + .001), t.about(.85), t.voice(each).pitch("0:" + low + " .4:" + high + " 1:" + low * .9)
            .mouth(.45, "ie").tense(.35).breath(".35").loud("0:0 .2:1 1:0").sound());
        return all;
    }

    /** It lives in dust: a dry little wheeze, a nose that never rests, and claws on stone. */
    private static void quarrymole() {
        make("quarrymole/sniff", 4, IDLE, t -> {
            Sound all = t.silence(.05);
            for (int i = 0; i < 3 + t.number % 2; i++) all.add(t.about(i * .15 + .001), t.about(.8), t.noise(.1, i % 2 == 0 ? "0:1500 1:3400" : "0:2300 1:1300", 2.2, "0:0 .4:1 1:0"));
            return all.add(.1, .25, t.voice(.4).pitch("0:260 1:210").mouth(.6, "m").tense(.4).growl(.4).sound());
        });
        make("quarrymole/hurt", 3, HURT, t -> t.voice(.33).pitch("0:430 .2:640 1:300").mouth(.62, t.pick("rAr", "eAr", "rer")).growl(.7).tense(.9).breath(".9").loud("0:0 .05:1 .5:.7 1:0")
            .sound().add(.02, .3, t.snaps(.25, 40, 1700, "0:1 1:0")));
        make("quarrymole/death", 2, DEATH, t -> t.voice(1.0).pitch("0:620 .2:560 .6:300 1:150").mouth(.68, "Aerum").growl(.7).tense(.7).breath("0:.5 1:2.5").unsteady(.07).loud("0:0 .04:1 .5:.6 1:0")
            .sound().add(.5, .6, t.snaps(.7, 35, 900, "0:1 1:.1")));
        make("quarrymole/rumble", 2, WARNING, t -> t.noise(1, "0:120 .5:190 1:320", 1.6, "0:0 .2:.5 .9:1 1:0").pulse(11, .7).add(.05, .7, t.snaps(.9, 28, 700, "0:.1 1:1")).drive(1.8).low(1100));
    }

    /** Old, slow and hollow: a groan from inside an iron shell. */
    private static void anvilback() {
        make("anvilback/ambient", 4, IDLE, t -> t.voice(1.3).pitch(t.pick("0:52 .4:60 1:43", "0:46 .6:44 1:56")).mouth(2.4, t.pick("ouo", "muo", "oau", "uom")).growl(.45).tense(.55).breath(".6")
            .loud("0:0 .2:1 .6:.7 1:0").sound().echo(.5, .6).add(.2, .12, t.ring(1, 310, "1 1.62 2.4")));
        make("anvilback/hurt", 3, HURT, t -> t.voice(.55).pitch("0:88 .2:104 1:58").mouth(2.1, t.pick("oau", "aou", "Aou")).growl(.6).tense(.8).breath(".5").loud("0:0 .05:1 .5:.6 1:0").sound().echo(.4, .5));
        make("anvilback/death", 1, DEATH, t -> t.voice(2.3).pitch("0:96 .2:84 .6:52 1:30").mouth(2.4, "Aaoum").growl(.6).tense(.6).breath("0:.4 1:1.8").unsteady(.05).loud("0:0 .04:1 .5:.7 .85:.3 1:0")
            .sound().echo(.7, .6).add(1.9, 1, t.thud(.7, 38)).add(1.9, .4, t.ring(1.1, 240, "1 1.62 2.4 3.7")));
        make("anvilback/rear", 2, WARNING, t -> t.voice(1.05).pitch("0:50 .5:78 .9:112 1:100").mouth(2.2, "uoaA").growl(.75).tense(.85).breath(".5").loud("0:0 .1:.5 .85:1 1:0").sound().drive(2).echo(.4, .5));
        make("anvilback/butt", 2, HURT + 1, t -> t.thud(.4, 62).add(0, .5, t.ring(.5, 410, "1 1.62 2.4 3.7")));
        make("anvilback/step", 3, IDLE - 2, t -> t.thud(.35, 44).add(.03, .25, t.snaps(.12, 60, 600, "0:1 1:0")));
    }

    /** A sack of lead that croaks: slow beats, one by one, in a wide wet throat. */
    private static void leadtoad() {
        make("leadtoad/ambient", 3, IDLE + 2, t -> t.voice(1.0).pitch(t.pick("0:26 .5:34 1:22", "0:22 .7:30 1:26", "0:30 1:20")).mouth(1.9, t.pick("uoau", "oau", "uao")).tense(.95).breath(".15").unsteady(.05)
            .loud("0:0 .12:1 .7:.9 1:0").sound().echo(.35, .4));
        make("leadtoad/hurt", 3, HURT, t -> t.voice(.4).pitch("0:70 .3:95 1:44").mouth(1.6, t.pick("Aou", "aou", "eou")).tense(.95).growl(.5).breath(".4").loud("0:0 .05:1 .6:.7 1:0").sound().add(0, .3, t.ring(.4, 290, "1 1.47 2.1")));
        make("leadtoad/death", 1, DEATH, t -> t.voice(1.7).pitch("0:85 .2:60 .5:30 1:9").mouth(1.8, "Aoaum").tense(.95).breath("0:.3 1:1.2").unsteady(.08).loud("0:0 .04:1 .6:.8 1:0").sound().add(1.5, .9, t.thud(.5, 42)).add(1.5, .4, t.ring(.7, 260, "1 1.47 2.1")));
        make("leadtoad/squat", 2, WARNING, t -> t.voice(.6).pitch("0:24 .6:38 1:62").mouth(1.9, "aou").tense(1).breath(".2").loud("0:0 .1:.8 .9:1 1:0").sound().overtones(2));
        make("leadtoad/leap", 2, HURT, t -> t.voice(.35).pitch("0:60 1:170").mouth(1.6, "uoA").tense(.8).growl(.5).breath(".5").loud("0:0 .2:1 1:0").sound().add(.1, .6, t.noise(.45, "0:300 .3:900 1:400", 1.2, "0:0 .3:1 1:0")));
        // Heard from below, before anything is seen: a tone that sinks, like a bomb's.
        make("leadtoad/fall", 1, WARNING, t -> t.noise(1, "0:1500 1:330", 9, "0:.1 .8:1 1:0").add(0, .5, t.noise(1, "0:500 1:180", 1.5, "0:.1 .8:1 1:0")));
        make("leadtoad/swell", 2, WARNING, t -> t.voice(.8).pitch("0:34 .7:88 1:150").mouth(1.6, "mmuo").tense(.7).breath(".6").loud("0:0 .3:.5 .9:1 1:0").sound().overtones(2).add(0, .4, t.noise(.8, "0:400 1:1500", 2, "0:0 .8:1 1:0")));
        make("leadtoad/tongue", 2, HURT, t -> t.noise(.22, "0:700 .4:3000 1:1200", 2.5, "0:0 .15:1 1:0").add(.03, .8, bubbles(t, .1, 420)));
    }

    /** A stag's bellow is ugly in life too. This one is warm underneath: a reed, two tones close together. */
    private static void mendingStag() {
        make("mending_stag/breathe", 3, IDLE - 1, t -> t.noise(.5, "0:900 .4:1500 1:600", 1.3, "0:0 .2:1 1:0").pulse(24, .5).add(0, .3, t.voice(.5).pitch("0:70 1:52").mouth(1.7, "mu").growl(.5).sound()));
        make("mending_stag/hurt", 3, HURT, t -> reed(t, .5, "0:180 .3:235 1:130", t.pick("eAo", "Aoe", "oAo"), .5));
        make("mending_stag/death", 1, DEATH, t -> reed(t, 1.9, "0:230 .2:210 .6:120 1:58", "Aaoum", .5).echo(.8, .5));
        make("mending_stag/bellow", 2, WARNING, t -> reed(t, 1.5, "0:95 .2:150 .7:172 1:110", "uoaaou", .35).echo(.8, .5));
        make("mending_stag/roar", 2, WARNING + 1, t -> t.voice(1.7).pitch("0:62 .15:98 .6:84 1:46").mouth(1.9, "oAAou").growl(1).tense(.9).breath("1.2").loud("0:0 .08:1 .7:.9 1:0").sound().overtones(2).echo(.9, .6));
        make("mending_stag/lower", 2, WARNING, t -> t.voice(.75).pitch("0:120 1:68").mouth(1.6, "oum").growl(.8).tense(.8).breath(".9").loud("0:0 .1:1 .7:.8 1:0").sound().overtones(2).add(.35, .5, t.snaps(.4, 30, 1100, "0:.2 1:1")));
        make("mending_stag/leap", 2, HURT, t -> t.voice(.3).pitch("0:110 1:165").mouth(1.6, "oA").growl(.5).tense(.8).breath("1").loud("0:0 .2:1 1:0").sound().add(.05, .7, t.thud(.25, 70)));
        make("mending_stag/strike", 2, HURT + 1, t -> t.thud(.3, 75).add(0, .8, t.snaps(.12, 70, 1300, "0:1 1:0")).add(0, .3, t.ring(.2, 760, "1 1.6 2.3")));
        make("mending_stag/graze", 3, IDLE - 5, t -> t.noise(.12, "0:2600 1:1500", 1.4, "0:0 .5:1 1:0").add(.14, .8, t.snaps(.3, 45, 1700, "0:1 1:.2")));
        make("mending_hind/kneel", 2, IDLE + 2, t -> reed(t, .7, "0:260 .4:300 1:210", t.pick("eum", "oem"), .1));
    }

    private static Sound reed(Take t, double seconds, String pitch, String vowels, double growl) {
        Sound low = t.voice(seconds).pitch(pitch).mouth(1.65, vowels).tense(.9).growl(growl).breath(".3").loud("0:0 .08:1 .65:.8 1:0").sound();
        return low.even().add(.015, .6, t.voice(seconds).pitch(pitch).mouth(1.4, vowels).tense(.7).growl(growl).breath(".3").loud("0:0 .1:1 .6:.7 1:0").sound());
    }

    /** Mandrills: hoarse barks from a deep chest, and a scream that tears at the top. */
    private static void mockmonkey() {
        make("mockmonkey/ambient", 5, IDLE, t -> barks(t, 1 + t.number % 3, .17, 210, 130, .55));
        make("mockmonkey/hurt", 3, HURT, t -> t.voice(.4).pitch("0:260 .15:520 .5:380 1:190").mouth(.95, t.pick("aAo", "AaA", "eAo")).growl(.7).tense(.9).breath(".5").loud("0:0 .04:1 .5:.7 1:0").sound());
        make("mockmonkey/death", 2, DEATH, t -> t.voice(1.3).pitch("0:480 .12:620 .4:340 .7:190 1:85").mouth(1, "aAAou").growl(.7).tense(.75).breath("0:.4 1:1.8").unsteady(.06).loud("0:0 .03:1 .5:.6 1:0").sound());
        make("mockmonkey/chatter", 3, WARNING, t -> t.voice(.62).pitch("0:95 .5:125 1:230").mouth(1, t.pick("oaA", "uoA", "oAA")).growl(.9).tense(.8).breath(".6").loud("0:0 .2:.6 .8:1 1:0").sound());
        make("mockmonkey/scream", 3, WARNING, t -> t.voice(1.05).pitch("0:300 .12:780 .3:" + (int) t.about(860) + " .7:700 1:260").mouth(.9, t.pick("aAAa", "eAAo", "aAea")).growl(.8).tense(.95).breath(".8").unsteady(.07).loud("0:0 .06:1 .7:.8 1:0").sound());
        make("mockmonkey/slam", 2, HURT, t -> t.thud(.35, 62).add(.01, .5, t.noise(.3, "0:900 1:200", 1.2, "0:1 .3:.4 1:0")));
    }

    /** @param each seconds that one bark lasts */
    private static Sound barks(Take t, int count, double each, double high, double low, double growl) {
        Sound all = t.silence(.05);
        for (int i = 0; i < count; i++) {
            all.add(i * each * 1.7 + .001, t.about(.85), t.voice(each).pitch("0:" + t.about(low) + " .25:" + t.about(high) + " 1:" + t.about(low)).mouth(1, t.pick("uAo", "oAu", "uao"))
                .growl(growl).tense(.75).breath(".5").loud("0:0 .1:1 .5:.7 1:0").sound());
        }
        return all;
    }

    /** A fennec: thin yaps that end in a purr, and a whistle through its teeth when it folds. The rest is the wind it makes. */
    private static void kitefox() {
        // The hoarse scream of a fox at night, with the wind whistling through it.
        make("kitefox/ambient", 4, IDLE + 1, t -> t.voice(.62).pitch(t.pick("0:300 .2:620 .6:560 1:260", "0:340 .3:700 1:300", "0:260 .5:520 1:240")).mouth(.72, t.pick("eAr", "iAa", "rAe")).growl(.8).tense(1).breath(".9")
            .loud("0:0 .1:1 .6:.7 1:0").sound().drive(1.7).add(.15, .25, t.noise(.6, "0:900 1:500", 1.8, "0:0 .3:1 1:0")));
        make("kitefox/hurt", 3, HURT, t -> t.voice(.32).pitch("0:430 .15:820 .5:680 1:330").mouth(.68, t.pick("iAe", "eAi", "iAr")).growl(.8).tense(1).breath(".6").loud("0:0 .05:1 .5:.7 1:0").sound().drive(1.8));
        make("kitefox/death", 2, DEATH, t -> t.voice(1.2).pitch("0:760 .12:900 .5:460 1:130").mouth(.75, "iAeor").growl(.75).tense(.8).breath("0:.4 1:2.2").unsteady(.06).loud("0:0 .04:1 .5:.6 1:0")
            .sound().drive(1.5).add(.5, .5, t.noise(.8, "0:1400 1:350", 1.4, "0:0 .3:1 1:0")));
        // Drawn like a blade, a little longer than a second.
        make("kitefox/razor", 2, WARNING, t -> t.noise(1.05, "0:700 .7:2600 1:4200", 2.4, "0:0 .6:.6 .95:1 1:0").add(.1, .35, t.ring(.9, 2300, "1 1.5 2.7"))
            .add(0, .5, t.voice(.9).pitch("0:190 1:360").mouth(.75, "rAe").growl(.95).tense(1).breath(".8").loud("0:0 .8:1 1:0").sound()));
        // As long as the wind-up, and it breaks off right before the wind comes.
        make("kitefox/inhale", 2, WARNING, t -> t.noise(.78, "0:500 1:2300", 2, "0:0 .5:.5 .95:1 1:0").add(0, .4, t.voice(.75).pitch("0:420 1:980").mouth(.5, "ui").tense(.1).breath("5").loud("0:0 .9:1 1:0").sound()));
        make("kitefox/gust", 2, HURT + 1, t -> t.noise(1.2, "0:1900 .2:1100 1:420", 1.1, "0:0 .05:1 .5:.6 1:0").pulse(7, .25).add(0, .5, t.noise(1.2, "0:300 1:170", 1.5, "0:0 .08:1 1:0")));
        // The higher it whistles, the nearer it is.
        make("kitefox/fold", 2, WARNING, t -> t.noise(.12, "0:1500 1:700", 1.3, "0:1 1:0").add(.15, 1, t.voice(1.2).pitch("0:900 .6:1500 1:2300").mouth(.45, "ui").tense(.1).breath("2").loud("0:0 .2:.6 .9:1 1:0").sound()));
        make("kitefox/land", 2, HURT, t -> t.thud(.3, 95).add(.01, .7, t.noise(.5, "0:1300 1:380", 1.2, "0:1 .3:.5 1:0")));
        // Round and round, faster and faster.
        make("kitefox/whirl", 1, WARNING, t -> t.noise(1.2, "0:500 1:1500", 1.6, "0:.2 .9:1 1:0").pulse(6, .8).add(1.15, 1, t.noise(1.4, "0:1500 1:900", 1.6, "0:1 .7:.8 1:0").pulse(11, .8)));
        make("kitefox/burst", 2, HURT - 2, t -> t.noise(.35, "0:800 .2:2200 1:600", 1.2, "0:0 .1:1 .4:.5 1:0"));
    }

    /** A wading bird: a harsh croak out of a long neck, dry like a wooden rattle. */
    private static void stormheron() {
        make("stormheron/ambient", 4, IDLE, t -> t.voice(.42).pitch("0:120 .3:145 1:85").mouth(.8, t.pick("rAr", "Aor", "rar", "rAo")).growl(.95).tense(1).breath(".7").loud("0:0 .06:1 .6:.7 1:0").sound().drive(2));
        make("stormheron/hurt", 3, HURT, t -> t.voice(.36).pitch("0:260 .2:390 1:170").mouth(.75, t.pick("Aer", "eAr", "rAe")).growl(.8).tense(1).breath(".6").loud("0:0 .04:1 .6:.7 1:0").sound().drive(2));
        make("stormheron/death", 2, DEATH, t -> t.voice(1.2).pitch("0:380 .2:330 .6:150 1:55").mouth(.85, "Aaror").growl(.9).tense(1).breath("0:.5 1:2").unsteady(.07).loud("0:0 .03:1 .5:.7 1:0").sound().drive(1.8).add(.6, .4, wings(t, .7, 7, 700)));
        make("stormheron/spear", 2, WARNING, t -> t.voice(.2).pitch("0:480 1:720").mouth(.75, "rA").growl(.7).tense(1).breath(".6").loud("0:0 .1:1 1:0").sound().add(.17, .9, t.ring(.09, 1250, "1 1.8 2.9")).add(.17, .8, t.noise(.06, "0:2400 1:700", 1.5, "0:1 1:0")));
        make("stormheron/wing_beat", 2, HURT - 2, t -> wings(t, .55, 4, 480));
    }

    /** @param beats in a second; @param hertz low for wide wings, high for small ones */
    private static Sound wings(Take t, double seconds, double beats, double hertz) {
        return t.noise(seconds, "0:" + hertz + " .5:" + hertz * 1.5 + " 1:" + hertz * .8, 1, "0:.7 .1:1 .7:.8 1:0").pulse(beats, .97).add(0, .5, t.noise(seconds, "" + hertz * 4, 1, "0:.3 .1:1 1:0").pulse(beats, .97));
    }

    /** A magpie the size of an eagle: a hard rattle, like coins shaken in a fist. */
    private static void goldwing() {
        make("goldwing/rattle", 4, IDLE + 1, t -> rattle(t, 5 + t.number % 3, .062, 820));
        make("goldwing/hurt", 3, HURT, t -> t.voice(.3).pitch("0:900 .15:1500 1:760").mouth(.5, t.pick("eAe", "Aie", "iAe")).growl(.85).tense(1).breath(".5").loud("0:0 .04:1 .6:.7 1:0").sound().drive(1.8));
        make("goldwing/death", 2, DEATH, t -> t.voice(.8).pitch("0:1500 .3:1050 1:380").mouth(.55, "iAeo").growl(.8).tense(.9).breath("0:.4 1:1.6").unsteady(.06).loud("0:0 .03:1 .5:.6 1:0").sound().add(.5, .7, rattle(t, 5, .09, 520)));
        make("goldwing/wings", 3, HURT - 3, t -> wings(t, .3, 7, 900));
    }

    private static Sound rattle(Take t, int count, double each, double hertz) {
        Sound all = t.silence(.05);
        for (int i = 0; i < count; i++) all.add(t.about(i * each + .001), t.about(.85), t.voice(each * .75).pitch("0:" + hertz * 1.15 + " 1:" + hertz * .85).mouth(.5, "Ae").growl(.6).tense(1).breath(".6").loud("0:0 .1:1 1:0").sound()
            .add(0, .35, t.ring(.03, 3300, "1 1.4")));
        return all;
    }

    /** It has no voice, that is the point. Only a heart and dry wings, both too close. */
    private static void hushmoth() {
        make("hushmoth/heartbeat", 1, HURT - 2, t -> heart(t, .6, 68, .17));
        make("hushmoth/burst", 2, HURT - 1, t -> wings(t, .7, 23, 1500).loud("0:1 .5:.6 1:0").add(0, .7, t.noise(.8, "0:3800 1:1500", 1, "0:0 .05:1 .3:.4 1:0")));
        make("hushmoth/needle", 2, HURT, t -> wings(t, .3, 46, 2300).loud("0:.3 .4:1 1:0").add(.08, .9, t.noise(.3, "0:5200 1:1500", 2.2, "0:0 .15:1 1:0")));
        make("hushmoth/gale", 2, HURT, t -> t.noise(.8, "0:300 .2:1300 1:260", 1.2, "0:0 .15:1 .4:.5 1:0").add(0, .6, t.thud(.4, 48)));
        make("hushmoth/wings", 2, IDLE, t -> wings(t, .4, 23, 1700));
    }

    /** Two soft knocks behind a rib cage. @param second when the other one comes: much sooner than the next beat, or nobody can count them. The third harmonic makes them heard on small loudspeakers. */
    private static Sound heart(Take t, double seconds, double hertz, double second) {
        return t.silence(seconds).add(.02, 1, t.thud(.3, hertz)).add(.04, .35, t.noise(.12, "" + hertz * 3, 3, "0:1 1:0"))
            .add(.02 + second, .7, t.thud(.35, hertz * .86)).add(.04 + second, .25, t.noise(.12, "" + hertz * 2.6, 3, "0:1 1:0"));
    }

    /** The three small ones that cling to armour: a thing of leather, a cat that isn't there, a dog that is all belly. */
    private static void curses() {
        make("clinger/step", 3, IDLE - 5, t -> t.snaps(.22, 38, 1300, "0:1 1:.3").add(0, .3, t.noise(.22, "0:500 1:800", 1.5, "0:0 .4:1 1:0")));
        make("clinger/hurt", 3, HURT, t -> t.voice(.32).pitch("0:300 .2:240 1:420").mouth(.7, t.pick("urA", "orA", "ure")).growl(1).tense(.9).breath("1.4").loud("0:0 .06:1 .6:.7 1:0").sound().add(0, .4, t.snaps(.25, 50, 900, "0:1 1:0")));
        make("clinger/death", 2, DEATH, t -> t.voice(1.0).pitch("0:430 .3:260 .6:300 1:90").mouth(.75, "Aruou").growl(1).tense(.8).breath("0:1 1:2.5").unsteady(.09).loud("0:0 .04:1 .5:.6 1:0").sound().add(.3, .6, t.snaps(.8, 30, 700, "0:.3 .5:1 1:0")));
        make("gone_cat/hiss", 2, WARNING, t -> t.noise(.95, "0:2600 .2:5200 1:3600", 1.3, "0:0 .06:1 .6:.6 1:0").pulse(38, .3).add(0, .45, t.voice(.5).pitch("0:210 1:150").mouth(.6, "eAe").growl(1).tense(1).breath("2").sound()));
        make("gone_cat/hurt", 3, HURT, t -> t.voice(.4).pitch("0:480 .25:830 .6:700 1:390").mouth(.62, t.pick("iAu", "eAo", "iau")).growl(.45).tense(.75).breath(".7").loud("0:0 .06:1 .6:.6 1:0").sound().echo(.35, .7));
        make("gone_cat/death", 2, DEATH, t -> t.voice(1.4).pitch("0:560 .2:760 .5:520 1:260").mouth(.65, "iAaou").growl(.3).tense(.5).breath("0:.4 .5:1.5 1:4").loud("0:0 .05:1 .5:.5 1:0").sound().echo(1.1, 1));
        make("gone_cat/hide", 2, IDLE - 2, t -> t.noise(.5, "0:4800 1:1800", 1.6, "0:0 .1:1 1:0").add(.05, .3, t.voice(.4).pitch("0:500 1:300").mouth(.62, "iu").tense(.2).breath("2").sound()));
        make("glutton_hound/belly", 4, IDLE + 1, t -> t.voice(1.2).pitch(t.pick("0:38 .3:55 .6:34 1:60", "0:50 .4:32 1:44", "0:30 .5:64 1:36")).mouth(2, t.pick("muoum", "umoau", "moumo")).tense(.35).growl(.6).breath(".3").unsteady(.12)
            .loud("0:0 .15:.8 .3:.4 .5:1 .7:.5 1:0").sound().add(.2, .4, bubbles(t, .8, 130)));
        make("glutton_hound/bite", 2, HURT - 2, t -> t.voice(.2).pitch("0:120 1:75").mouth(1.3, "Am").growl(.6).tense(.7).breath("1").loud("0:0 .2:1 1:0").sound().add(.1, .9, t.noise(.07, "0:1500 1:500", 1.3, "0:1 1:0")).add(.17, .6, bubbles(t, .14, 300)));
        make("glutton_hound/inhale", 1, WARNING, t -> t.noise(1.5, "0:380 .8:1300 1:1700", 2.2, "0:0 .3:.5 .9:1 1:0").add(0, .7, t.voice(1.4).pitch("0:70 1:125").mouth(1.6, "uoA").growl(.8).tense(.5).breath("2").loud("0:0 .8:1 1:0").sound()));
        make("glutton_hound/hurt", 3, HURT, t -> t.voice(.4).pitch("0:150 .2:260 1:115").mouth(1.4, t.pick("oAu", "aou", "uao")).growl(.45).tense(.65).breath(".5").loud("0:0 .06:1 .5:.6 1:0").sound());
        make("glutton_hound/death", 1, DEATH, t -> t.voice(1.6).pitch("0:260 .2:210 .5:105 1:45").mouth(1.5, "Aaoum").growl(.5).tense(.5).breath("0:.4 1:1.4").unsteady(.07).loud("0:0 .04:1 .5:.7 1:0").sound().add(.9, .7, bubbles(t, .9, 110)));
    }

    /** The Emberwolf's grandfather. Same fire, twice the chest, and a roar that shakes the hall. */
    private static void oldCinder() {
        make("old_cinder/growl", 3, WARNING, t -> t.voice(1.4).pitch("0:36 .5:46 1:58").mouth(2, t.pick("mrro", "morA", "umrr")).growl(.95).tense(.85).breath(".8").loud("0:0 .15:.8 .8:1 1:0").sound().drive(2.5).echo(.6, .4).add(.1, .25, t.snaps(1.2, 35, 2200, "0:.3 1:1")));
        make("old_cinder/ambient", 3, IDLE, t -> t.voice(1.6).pitch(t.pick("0:38 .4:44 1:33", "0:34 1:40")).mouth(2, t.pick("mum", "omu", "mom")).growl(.7).tense(.55).breath("1.4").loud("0:0 .25:1 .6:.7 1:0").sound().add(.2, .4, t.snaps(1.2, 14, 1800, "0:.4 .5:1 1:.2")));
        make("old_cinder/roar", 2, BOSS, t -> t.voice(2.2).pitch("0:62 .15:118 .5:128 1:52").mouth(1.8, "oAAaou").growl(.95).tense(1).breath("1").unsteady(.05).loud("0:0 .1:1 .6:.9 1:0").sound().drive(3.5).add(0, .5, t.noise(2.2, "0:900 .3:2600 1:700", 1, "0:0 .15:1 1:0")).echo(1.2, .5));
        make("old_cinder/hurt", 3, HURT + 1, t -> t.voice(.6).pitch("0:140 .2:195 1:84").mouth(1.7, t.pick("eAo", "Aao", "oAu")).growl(.8).tense(.9).breath(".7").loud("0:0 .05:1 .5:.6 1:0").sound().drive(2).add(0, .3, t.snaps(.4, 50, 2600, "0:1 1:0")));
        make("old_cinder/death", 1, BOSS, t -> t.voice(3.6).pitch("0:170 .1:190 .4:95 .7:52 1:24").mouth(1.9, "AAaooum").growl(.8).tense(.8).breath("0:.6 .6:1 1:2.5").unsteady(.05).loud("0:0 .03:1 .4:.8 .8:.35 1:0").sound().drive(1.8)
            .add(1.6, .5, t.noise(2.2, "0:4200 1:900", 1, "0:0 .3:1 1:0")).add(1.4, .3, t.snaps(2.4, 25, 2000, "0:1 1:.1")).echo(1.4, .5));
        make("old_cinder/inhale", 1, WARNING, t -> t.noise(1.3, "0:350 .9:2100 1:2400", 1.8, "0:0 .4:.5 .95:1 1:0").add(0, .6, t.voice(1.15).pitch("0:42 1:90").mouth(1.9, "uorA").growl(1).tense(.8).breath("1.5").loud("0:0 .9:1 1:0").sound()).add(.2, .4, t.snaps(1.05, 60, 2800, "0:.1 1:1")));
        make("old_cinder/howl", 1, BOSS, t -> t.voice(3.4).pitch("0:88 .15:165 .35:210 .75:200 1:98").mouth(1.75, "uooaoou").growl(.35).tense(.65).breath(".4").unsteady(.015).loud("0:0 .12:.7 .35:1 .8:.8 1:0").sound().drive(1.5).echo(1.8, .7).add(.3, .12, t.snaps(3, 20, 2200, "0:.3 .4:1 1:0")));
    }

    /** The oldest heron. Its croak rolls like far thunder, and its screech splits the air. */
    private static void longThunder() {
        make("long_thunder/croak", 3, HURT - 3, t -> t.voice(1.1).pitch(t.pick("0:44 .4:58 1:36", "0:52 .6:40 1:48")).mouth(1.35, t.pick("rAor", "orar", "raor")).growl(1).tense(1).breath(".5").loud("0:0 .1:1 .4:.5 .6:.9 1:0").sound().drive(2).echo(.9, .5));
        make("long_thunder/hurt", 3, HURT + 1, t -> t.voice(.55).pitch("0:170 .2:255 1:105").mouth(1.15, t.pick("Aer", "rAe", "eAr")).growl(.9).tense(1).breath(".6").loud("0:0 .04:1 .6:.6 1:0").sound().drive(2.2).echo(.5, .3));
        make("long_thunder/death", 1, BOSS, t -> t.voice(3.0).pitch("0:260 .1:330 .4:150 .7:66 1:26").mouth(1.3, "eAaroor").growl(.9).tense(1).breath("0:.5 1:2").unsteady(.06).loud("0:0 .03:1 .5:.8 1:0").sound().drive(2).add(1.5, .5, wings(t, 1.6, 3.5, 380)).echo(1.8, .7));
        make("long_thunder/call", 2, WARNING + 1, t -> t.voice(1.3).pitch("0:140 .3:290 .5:240 1:330").mouth(1.1, "orAeA").growl(.55).tense(.95).breath(".35").loud("0:0 .1:.9 .4:.7 .9:1 1:0").sound().echo(1.4, .6));
        make("long_thunder/screech", 2, BOSS, t -> t.voice(.8).pitch("0:560 .15:980 .7:900 1:480").mouth(.95, "eAAe").growl(.85).tense(1).breath(".9").loud("0:0 .05:1 .7:.9 1:0").sound().drive(3).echo(.9, .4));
        make("long_thunder/flap", 3, HURT - 1, t -> wings(t, .75, 2.6, 260));
        make("long_thunder/inhale", 1, WARNING, t -> t.noise(1, "0:260 1:1250", 2.4, "0:0 .5:.5 .95:1 1:0").pulse(6, .3).add(0, .5, t.snaps(.95, 40, 4200, "0:.1 1:1")));
        make("long_thunder/gust", 1, BOSS - 1, t -> t.noise(1.4, "0:1500 .2:900 1:320", 1, "0:0 .05:1 .5:.6 1:0").pulse(9, .3).add(0, .7, t.noise(1.4, "0:260 1:140", 1.5, "0:0 .08:1 1:0")));
        // Sparks that come faster and faster.
        make("long_thunder/charge", 1, WARNING, t -> t.snaps(1.2, 25, 5200, "0:.2 1:.6").add(.45, .9, t.snaps(.75, 110, 6200, "0:.2 1:1")).add(0, .6, t.voice(1.2).pitch("0:100 1:420").mouth(.7, "ri").tense(1).growl(.4).breath(".3").loud("0:0 .9:1 1:0").sound()));
        make("long_thunder/leap", 2, HURT - 1, t -> wings(t, .9, 3.2, 420));
    }

    /** A hill that breathes. Half of what is heard is the room inside her shell. */
    private static void grandmotherShell() {
        make("grandmother_shell/voice", 3, WARNING, t -> t.voice(2.0).pitch(t.pick("0:30 .4:41 1:27", "0:27 .7:38 1:33", "0:36 .5:30 1:25")).mouth(3.3, t.pick("uoau", "moao", "ouAo")).growl(.5).tense(.75).breath(".6").loud("0:0 .2:1 .7:.8 1:0").sound().drive(1.8).overtones(2).echo(1.3, .8));
        make("grandmother_shell/ambient", 3, IDLE, t -> t.voice(1.9).pitch(t.pick("0:34 .5:29 1:26", "0:28 .5:33 1:27")).mouth(3.3, t.pick("mum", "uom", "mou")).growl(.3).tense(.45).breath("1.2").loud("0:0 .3:1 .6:.7 1:0").sound().echo(1, .7));
        make("grandmother_shell/hurt", 3, HURT + 1, t -> t.voice(.8).pitch("0:62 .2:75 1:40").mouth(2.9, t.pick("Aou", "oau", "aoA")).growl(.65).tense(.9).breath(".5").loud("0:0 .05:1 .5:.6 1:0").sound().drive(1.8).echo(.9, .7));
        make("grandmother_shell/death", 1, BOSS, t -> t.voice(3.8).pitch("0:80 .15:74 .5:44 1:18").mouth(3.2, "AAaoum").growl(.6).tense(.85).breath("0:.5 1:1.8").unsteady(.05).loud("0:0 .04:1 .5:.75 .85:.3 1:0").sound().drive(1.6).echo(1.8, .9).add(3.3, 1, t.thud(1.1, 34)));
        make("grandmother_shell/step", 3, HURT - 2, t -> t.thud(.7, 36).add(.02, .4, t.snaps(.25, 60, 480, "0:1 1:0")).echo(.6, .4));
    }

    /** Nothing in its throat but air: whispers, wide soft wings, and a heart as slow as sleep. */
    private static void theQuietOne() {
        make("the_quiet_one/hurt", 3, HURT - 1, t -> t.voice(.7).pitch("0:290 .2:350 1:190").mouth(1.5, t.pick("uei", "oeu", "uie")).tense(.1).breath("7").loud("0:0 .1:1 .5:.5 1:0").sound().add(0, .7, wings(t, .6, 17, 900)).echo(.9, .7));
        make("the_quiet_one/death", 1, DEATH + 1, t -> t.voice(3.0).pitch("0:330 .2:290 1:85").mouth(1.6, "ieaoum").tense(.15).breath("0:3 1:9").loud("0:0 .08:1 .5:.6 1:0").sound().add(.2, .7, wings(t, 2.4, 13, 700).loud("0:1 .6:.6 1:0")).echo(1.9, 1));
        make("the_quiet_one/flutter", 3, HURT - 4, t -> wings(t, .8, 9, 520));
        make("the_quiet_one/swoop", 2, WARNING, t -> t.noise(1.1, "0:240 .7:760 1:300", 1.6, "0:0 .65:1 1:0").add(0, .5, t.voice(1.1).pitch("0:120 .7:180 1:110").mouth(1.6, "uou").tense(0).breath("5").loud("0:0 .7:1 1:0").sound()));
        make("the_quiet_one/heartbeat", 1, WARNING - 1, t -> heart(t, .6, 52, .13).overtones(1.5).echo(.2, .3));
        make("the_quiet_one/caught", 2, WARNING, t -> wings(t, .9, 19, 1000).loud("0:1 .5:.7 1:0").add(0, .9, t.voice(.6).pitch("0:380 .2:520 1:260").mouth(1.3, "iAe").tense(.3).breath("4").loud("0:0 .05:1 1:0").sound()).echo(.6, .5));
        // It swallows the noise: air drawn inwards, and one deep content hum.
        make("the_quiet_one/fed", 1, WARNING, t -> t.noise(.9, "0:3000 1:500", 2.5, "0:0 .8:1 1:0").add(.7, 1, t.voice(1.3).pitch("0:78 1:58").mouth(2, "omm").tense(.3).breath(".8").sound()).echo(.8, .6));
    }

    /** Sounds that belong to every beast. */
    private static void shared() {
        // Out of its cage: a chain of pages torn, and a breath that has waited for long.
        make("beast/breakout", 1, WARNING, t -> t.voice(1.2).pitch("0:70 .4:150 1:90").mouth(1.5, "mrAAo").growl(.9).tense(.9).breath("1.2").loud("0:0 .3:1 1:0").sound().drive(2).add(0, .7, t.snaps(.5, 70, 1800, "0:.3 .6:1 1:0")).echo(.8, .5));
        // It has lost its footing: three dazed tones, going down, the same for all beasts so that a player learns it.
        make("beast/open", 1, WARNING, t -> t.thud(.3, 80).add(.05, .8, t.ring(.5, 1180, "1 2.01 3.02")).add(.23, .8, t.ring(.5, 940, "1 2.01 3.02")).add(.41, .8, t.ring(.8, 700, "1 2.01 3.02")));
    }

    /** A river wolf: a wet growl from a long throat, teeth that meet, and a stone on a stone. */
    private static void riptail() {
        make("riptail/ambient", 4, IDLE, t -> t.voice(.75).pitch("0:105 .3:135 1:80").mouth(.85, t.pick("rAr", "urA", "rAo", "oAr")).growl(.95).tense(.9).breath(".9").loud("0:0 .15:1 .7:.7 1:0").sound().add(.1, .3, bubbles(t, .5, 300)));
        make("riptail/hurt", 3, HURT, t -> t.voice(.34).pitch("0:420 .2:690 1:260").mouth(.75, t.pick("iAe", "eAi", "eiA")).growl(.85).tense(1).breath(".7").loud("0:0 .05:1 .6:.6 1:0").sound().drive(1.6));
        make("riptail/death", 2, DEATH, t -> t.voice(1.15).pitch("0:620 .2:540 .6:240 1:80").mouth(.8, "iAeou").growl(.8).tense(.8).breath("0:.4 1:1.8").unsteady(.06).loud("0:0 .04:1 .5:.6 1:0").sound().add(.5, .5, bubbles(t, .6, 380)));
        make("riptail/tap", 2, WARNING, t -> t.ring(.14, 1650, "1 1.71 2.6").add(.001, .5, t.snaps(.03, 60, 3000, "0:1 1:0")));
        make("riptail/bite", 2, WARNING, t -> t.voice(.22).pitch("0:210 1:330").mouth(.8, "rA").growl(.9).tense(1).breath(".6").loud("0:0 .2:1 1:0").sound().add(.14, 1, t.snaps(.05, 70, 1500, "0:1 1:0")));
        make("riptail/snarl", 3, WARNING, t -> t.voice(.9).pitch("0:130 .3:260 .7:230 1:120").mouth(.85, t.pick("rAAe", "reAr", "rAeA")).growl(1).tense(1).breath("1").unsteady(.05).loud("0:0 .12:1 .7:.9 1:0").sound().drive(2));
    }

    /** A dead horse: the neigh is there, but most of it is wind through a skull. */
    private static void gravemare() {
        make("gravemare/ambient", 4, IDLE, t -> t.voice(1.1).pitch("0:150 .3:190 1:80").mouth(1.6, t.pick("eoum", "oum", "reou")).growl(.6).tense(.4).breath("3").unsteady(.06).loud("0:0 .2:1 .6:.6 1:0").sound().echo(.8, .7));
        make("gravemare/hurt", 3, HURT, t -> neigh(t, .55, "0:330 .2:520 1:230").echo(.5, .5));
        make("gravemare/death", 1, DEATH, t -> neigh(t, 2.0, "0:560 .15:620 .6:260 1:70").echo(1.3, .8).add(1.5, .7, t.snaps(.6, 30, 1100, "0:1 1:.1")));
        make("gravemare/neigh", 2, WARNING, t -> neigh(t, 1.5, "0:300 .15:640 .5:560 1:210").echo(1, .6));
        make("gravemare/snort", 2, IDLE + 3, t -> t.noise(.45, "0:1100 .3:1900 1:700", 1.2, "0:0 .1:1 1:0").pulse(27, .7).add(0, .4, t.voice(.4).pitch("0:80 1:55").mouth(1.7, "mu").growl(.7).sound()));
        make("gravemare/kick", 2, HURT, t -> t.voice(.3).pitch("0:190 1:260").mouth(1.6, "oA").growl(.8).tense(.8).breath("1.5").loud("0:0 .2:1 1:0").sound().add(.15, .8, t.noise(.2, "0:500 1:1300", 1.2, "0:0 .5:1 1:0")));
        make("gravemare/stamp", 2, HURT, t -> t.thud(.4, 58).overtones(1).add(.01, .5, t.ring(.2, 540, "1 1.7 2.8")));
        make("gravemare/gallop", 2, HURT - 3, t -> t.thud(.16, 85).overtones(.6).add(.07, .7, t.thud(.14, 74).overtones(.6)));
        make("gravemare/held", 2, WARNING, t -> neigh(t, .9, "0:420 .3:300 .5:380 1:150").echo(.9, .8));
    }

    /** The squid of the ink lakes. Pressure and slow bubbles, and far below them something that sings. */
    private static void fatherFathom() {
        make("father_fathom/ambient", 3, IDLE, t -> t.voice(1.8).pitch(t.pick("0:56 .5:70 1:48", "0:64 .6:50 1:58")).mouth(2.6, t.pick("mum", "mom", "umu")).tense(.3).breath(".5").loud("0:0 .3:1 .7:.7 1:0").sound().overtones(.7).low(1200).add(.3, .5, bubbles(t, 1.2, 140)).echo(1.2, 1));
        make("father_fathom/voice", 3, WARNING, t -> t.voice(2.4).pitch(t.pick("0:58 .5:82 1:49", "0:74 .4:52 1:66", "0:50 .7:90 1:60")).mouth(2.6, t.pick("muoum", "uoau", "moum")).growl(.15).tense(.45).breath(".4").unsteady(.02)
            .loud("0:0 .25:1 .7:.8 1:0").sound().overtones(2).low(1500).add(.4, .5, bubbles(t, 1.6, 120)).echo(1.6, 1));
        make("father_fathom/hurt", 3, HURT + 1, t -> t.voice(.7).pitch("0:120 .2:175 1:70").mouth(2.3, t.pick("oau", "uAo", "aou")).growl(.4).tense(.6).breath(".5").loud("0:0 .06:1 .5:.6 1:0").sound().overtones(1).low(2200).add(.05, .6, bubbles(t, .5, 190)).echo(.7, .6));
        make("father_fathom/death", 1, BOSS, t -> t.voice(3.6).pitch("0:180 .15:160 .5:80 1:28").mouth(2.6, "Aoaouum").growl(.4).tense(.6).breath("0:.4 1:1.6").unsteady(.05).loud("0:0 .05:1 .5:.75 1:0").sound().overtones(1.5).low(2000).add(1.2, .7, bubbles(t, 2.4, 95)).echo(1.8, 1));
        make("father_fathom/swell", 2, WARNING, t -> t.voice(1.2).pitch("0:44 .8:105 1:130").mouth(2.4, "muoa").growl(.5).tense(.7).breath(".8").loud("0:0 .4:.6 .9:1 1:0").sound().overtones(2).add(.1, .6, bubbles(t, 1, 230)));
        make("father_fathom/jet", 2, WARNING + 1, t -> t.noise(.9, "0:350 .15:1900 1:500", 1.5, "0:0 .06:1 .5:.5 1:0").add(.05, .5, bubbles(t, .7, 310)));
        make("father_fathom/choke", 2, WARNING, t -> bubbles(t, 1.4, 150).add(0, .8, t.voice(1.3).pitch("0:90 .5:62 1:105").mouth(2.3, "uaou").growl(1).tense(.8).breath("1").loud("0:0 .1:1 .4:.3 .6:1 1:0").sound().overtones(1.5)));
    }

    /** A bear so old that its breath freezes: a tired, wide chest, and ice that creaks with every sound it makes. */
    private static void slowWinter() {
        make("slow_winter/voice", 3, WARNING - 3, t -> t.voice(1.2).pitch(t.pick("0:48 .4:62 1:40", "0:56 .6:44 1:50", "0:44 .5:58 1:38")).mouth(2.1, t.pick("uoau", "mouo", "oaum")).growl(.7).tense(.6).breath("1.3")
            .loud("0:0 .15:1 .6:.7 1:0").sound().add(.2, .3, ice(t, .8, 14)));
        make("slow_winter/hurt", 3, HURT + 1, t -> t.voice(.55).pitch("0:125 .2:178 1:76").mouth(1.8, t.pick("eAo", "oAu", "Aou")).growl(.75).tense(.85).breath(".9").loud("0:0 .05:1 .5:.6 1:0").sound().drive(1.7).add(0, .4, ice(t, .35, 40)));
        make("slow_winter/death", 1, BOSS, t -> t.voice(3.4).pitch("0:150 .12:168 .45:84 .75:46 1:24").mouth(2, "AAaooum").growl(.7).tense(.7).breath("0:.7 .6:1.4 1:3").unsteady(.05).loud("0:0 .03:1 .45:.75 .8:.35 1:0").sound().drive(1.5)
            .add(1.6, .5, ice(t, 1.6, 22)).add(2.7, 1, t.thud(.8, 38)).echo(1.2, .5));
        make("slow_winter/roar", 2, BOSS, t -> t.voice(2.0).pitch("0:58 .2:112 .55:120 1:48").mouth(1.9, "uoAAou").growl(.9).tense(.95).breath("1.2").unsteady(.05).loud("0:0 .12:1 .65:.9 1:0").sound().drive(3)
            .add(.1, .4, t.noise(1.9, "0:5200 .4:7000 1:3800", 1.4, "0:0 .2:1 1:0")).echo(1.1, .5));
        // As long as the wind-up, and it breaks off right before the frost comes.
        make("slow_winter/inhale", 1, WARNING, t -> t.noise(1.2, "0:420 .9:2600 1:2900", 1.9, "0:0 .4:.5 .95:1 1:0").add(0, .5, t.voice(1.1).pitch("0:44 1:86").mouth(2, "uoa").growl(.9).tense(.6).breath("2").loud("0:0 .9:1 1:0").sound()));
        make("slow_winter/breath", 2, WARNING, t -> t.noise(2, "0:6800 .3:5200 1:3000", 1.2, "0:0 .05:1 .7:.8 1:0").pulse(9, .3).add(0, .6, t.noise(2, "0:900 1:380", 1.3, "0:0 .08:1 .8:.7 1:0")).add(.1, .35, ice(t, 1.7, 26)));
    }

    /** Ice under too much weight: short high cracks, each with a little ring. @param cracks in a second */
    private static Sound ice(Take t, double seconds, double cracks) {
        Sound all = t.snaps(seconds, cracks, 4600, "0:1 1:.4");
        for (double at = 0; at < seconds; at += t.about(3 / cracks)) all.add(at, t.about(.4), t.ring(.18, t.about(2300), "1 1.41 2.2 3.1"));
        return all;
    }

    /** A bull with a chest like a barrel. It lows before it runs, and iron knocks against its ribs when it is hit. */
    private static void nineSwords() {
        make("nine_swords/grunt", 4, IDLE + 1, t -> t.voice(t.pick(.6, .9)).pitch(t.pick("0:58 .4:72 1:50", "0:66 .3:54 1:60")).mouth(2, t.pick("muo", "omu", "umo", "mou")).growl(.5).tense(.7).breath(".9").loud("0:0 .15:1 .6:.6 1:0").sound());
        make("nine_swords/snort", 3, WARNING - 2, t -> t.noise(.5, "0:700 .2:1500 1:520", 1.2, "0:0 .08:1 .5:.5 1:0").pulse(24, .4).add(0, .5, t.voice(.45).pitch("0:74 1:48").mouth(1.9, "mu").growl(.8).tense(.6).breath("1.5").sound()));
        make("nine_swords/hurt", 3, HURT + 1, t -> t.voice(.6).pitch("0:120 .2:185 .6:150 1:82").mouth(1.8, t.pick("uAo", "mAu", "oAu")).growl(.6).tense(.9).breath(".5").loud("0:0 .05:1 .6:.7 1:0").sound().drive(1.8)
            .add(.02, .35, t.ring(.5, 980, "1 1.83 2.9 4.4")));
        make("nine_swords/death", 1, BOSS, t -> t.voice(3.2).pitch("0:160 .12:210 .4:130 .7:66 1:28").mouth(2, "mAAaoum").growl(.6).tense(.8).breath("0:.4 .6:.9 1:2.2").unsteady(.05).loud("0:0 .04:1 .5:.75 .85:.3 1:0").sound().drive(1.6)
            .add(2.5, 1, t.thud(.8, 40)).add(2.55, .5, t.ring(.9, 760, "1 1.83 2.9 4.4 5.7")).echo(1, .4));
        make("nine_swords/bellow", 2, BOSS, t -> t.voice(2.1).pitch("0:82 .2:148 .6:172 .85:150 1:70").mouth(2, "muoAAou").growl(.45).tense(.95).breath(".5").unsteady(.02).loud("0:0 .12:.9 .5:1 .85:.8 1:0").sound().drive(2).overtones(1.2).echo(1.2, .5));
        // Right before the gallop, so short and rising.
        make("nine_swords/roar", 2, WARNING + 1, t -> t.voice(.75).pitch("0:96 .5:168 1:205").mouth(1.9, "muA").growl(.7).tense(1).breath(".7").loud("0:0 .1:.7 .85:1 1:0").sound().drive(2.5));
    }

    /** The first beast has no throat, only pages. Whatever it does, a library moves with it, and far below that something breathes. */
    private static void hundredhide() {
        make("hundredhide/rustle", 4, IDLE, t -> pages(t, .9, 5 + t.number).add(.1, .4, t.voice(1).pitch("0:42 1:36").mouth(2.2, t.pick("um", "mo", "ou")).tense(.2).breath("4").loud("0:0 .4:1 1:0").sound()));
        make("hundredhide/hurt", 3, HURT + 1, t -> t.noise(.4, "0:3200 .3:5200 1:1400", 1.1, "0:0 .05:1 .5:.5 1:0").pulse(60, .6).add(0, .7, t.voice(.5).pitch("0:140 .2:210 1:80").mouth(1.6, t.pick("eAo", "oAe", "iAo")).growl(.9).tense(.6).breath("3").loud("0:0 .06:1 1:0").sound()));
        make("hundredhide/death", 1, BOSS, t -> pages(t, 3.2, 14).loud("0:.6 .4:1 .8:.6 1:0").add(0, .9, t.voice(3).pitch("0:190 .15:230 .5:110 1:32").mouth(2, "AeAaoum").growl(.7).tense(.5).breath("0:1.5 1:6").unsteady(.07).loud("0:0 .05:1 .5:.7 1:0").sound()).echo(1.6, .7));
        // One big sheet, bent slowly and pressed flat at the end.
        make("hundredhide/fold", 3, WARNING, t -> pages(t, 1.6, 9).loud("0:.3 .7:.8 .9:1 1:.2").add(1.45, 1, t.thud(.35, 90)).add(1.45, .6, t.noise(.2, "0:2600 1:700", 1.2, "0:1 1:0")));
        make("hundredhide/crouch", 2, WARNING - 2, t -> pages(t, .7, 12).loud("0:.2 .8:1 1:0").add(0, .5, t.voice(.7).pitch("0:60 1:104").mouth(1.9, "uoa").growl(1).tense(.5).breath("3").loud("0:0 .8:1 1:0").sound()));
        make("hundredhide/snap", 2, HURT + 1, t -> t.noise(.14, "0:3600 .3:1800 1:600", 1.1, "0:1 .3:.6 1:0").add(.01, .8, t.thud(.2, 130)).add(.02, .4, pages(t, .3, 20)));
    }

    /** Heavy sheets that are turned. @param sheets in a second */
    private static Sound pages(Take t, double seconds, double sheets) {
        Sound all = t.silence(seconds);
        for (double at = 0; at < seconds - .1; at += t.about(1 / sheets)) {
            all.add(at + .001, t.about(.8), t.noise(t.about(.22), "0:" + t.about(1700) + " .5:" + t.about(4200) + " 1:" + t.about(2400), 1.3, "0:0 .3:1 .6:.4 .75:.8 1:0"));
        }
        return all;
    }

    /** The shiver of a horse's voice, about eleven times a second. */
    private static Sound neigh(Take t, double seconds, String pitch) {
        return t.voice(seconds).pitch(pitch).mouth(1.5, "ieAeo").growl(.5).tense(.75).breath("1.6").unsteady(.05).loud("0:0 .06:1 .6:.7 1:0").sound().pulse(11, .6);
    }

    /** A chest like a boiler: slow breath over grit, no real voice until it is angry, and always something that simmers. */
    private static void lavaLizard() {
        make("lava_lizard/ambient", 4, IDLE, t -> t.noise(1.1, t.pick("0:500 .5:900 1:420", "0:420 .4:760 1:600", "0:640 .6:480 1:380"), 1.4, "0:0 .3:1 .6:.6 1:0").pulse(t.about(13), .45)
            .add(.1, .8, t.voice(.9).pitch(t.pick("0:44 .5:52 1:38", "0:50 .4:40 1:46")).mouth(1.8, t.pick("ou", "um", "uo")).growl(1).tense(.7).breath("1.4").loud("0:0 .3:1 1:0").sound()).add(.1, .3, bubbles(t, .8, 150)));
        make("lava_lizard/hurt", 3, HURT, t -> t.voice(.42).pitch("0:120 .2:185 1:78").mouth(1.7, t.pick("eAo", "Aeu", "eao")).growl(.9).tense(.95).breath("1.1").loud("0:0 .05:1 .5:.6 1:0").sound().drive(1.8)
            .add(0, .4, t.snaps(.2, 60, 1400, "0:1 1:0")));
        make("lava_lizard/death", 1, DEATH, t -> t.voice(2).pitch("0:170 .15:190 .5:84 1:30").mouth(1.8, "eAaoum").growl(.9).tense(.8).breath("0:.6 .6:1.4 1:3").unsteady(.07).loud("0:0 .04:1 .5:.7 1:0").sound().drive(1.5)
            .add(.9, .7, t.noise(1.3, "0:5200 1:1100", 1, "0:0 .15:1 1:0")).add(1.3, .8, t.thud(.5, 48)).add(1.2, .4, t.snaps(1, 16, 1800, "0:1 1:.1")));
        make("lava_lizard/hiss", 2, WARNING, t -> t.noise(.7, "0:2600 .5:4200 1:3300", 1.2, "0:0 .15:.7 .8:1 1:0").pulse(31, .35).add(0, .6, t.voice(.7).pitch("0:62 1:98").mouth(1.7, "mrA").growl(1).tense(.9).breath("1.5").loud("0:0 .8:1 1:0").sound()));
        make("lava_lizard/snap", 2, HURT + 1, t -> t.voice(.2).pitch("0:130 1:84").mouth(1.7, "Ao").growl(.9).tense(1).breath(".9").loud("0:.3 .3:1 1:0").sound().add(.1, 1, t.thud(.14, 120)).add(.1, .7, t.ring(.08, 1100, "1 1.7 2.6")));
        // It gurgles upwards: something is about to come out.
        make("lava_lizard/gargle", 2, WARNING, t -> bubbles(t, .75, 190).loud("0:.3 .8:1 1:0").add(0, .8, t.voice(.8).pitch("0:48 .7:92 1:124").mouth(1.8, "umoA").growl(1).tense(.7).breath("1").loud("0:0 .2:.5 .9:1 1:0").sound()));
        make("lava_lizard/spit", 2, HURT + 1, t -> t.noise(.3, "0:500 .2:2100 1:600", 1.6, "0:0 .08:1 .5:.4 1:0").add(0, .8, t.voice(.24).pitch("0:150 1:70").mouth(1.7, "uA").growl(.8).tense(1).breath("1.5").loud("0:0 .1:1 1:0").sound()).add(.05, .4, bubbles(t, .2, 240)));
        // As long as its wind-up, and louder and higher to the end, like a fire that gets air.
        make("lava_lizard/inhale", 2, WARNING, t -> t.noise(1.45, "0:380 .6:1100 1:2300", 1.8, "0:0 .3:.4 .95:1 1:0").pulse(17, .3).add(0, .6, t.voice(1.45).pitch("0:40 .6:66 1:112").mouth(1.9, "uoA").growl(.9).tense(.6).breath("2.2").loud("0:0 .5:.5 .95:1 1:0").sound())
            .add(.2, .35, t.snaps(1.2, 34, 2400, "0:.1 1:1")));
        make("lava_lizard/roar", 2, WARNING + 1, t -> t.voice(1.7).pitch("0:88 .2:126 .7:104 1:58").mouth(1.9, "AAoAo").growl(1).tense(1).breath("1.3").unsteady(.03).loud("0:0 .05:1 .75:.8 1:0").sound().drive(2.4).add(0, .9, t.noise(1.7, "0:700 .3:1300 1:500", .8, "0:0 .06:1 .8:.8 1:0")));
        make("lava_lizard/choke", 2, HURT + 1, t -> t.voice(.3).pitch("0:230 .4:120 1:160").mouth(1.6, "eAu").growl(.9).tense(1).breath(".6").loud("0:0 .08:1 .7:.3 1:0").sound().add(.28, 1, bubbles(t, .6, 170)).add(.34, .8, t.voice(.26).pitch("0:140 1:64").mouth(1.7, "ou").growl(1).tense(.9).breath("1.5").loud("0:0 .15:1 1:0").sound())
            .add(.7, .6, t.noise(.7, "0:4200 1:1300", 1, "0:0 .15:1 1:0")));
    }

    // Spearbill

    /** A bird with the chest of an ox. Its throat has two voices at once that don't quite agree, as those of real penguins do. */
    private static void penguin() {
        make("penguin/ambient", 4, IDLE, t -> t.voice(t.pick(.5, .8)).pitch(t.pick("0:92 .3:120 1:80", "0:84 .5:104 1:76")).mouth(1.25, t.pick("rom", "ora", "uro", "mor")).growl(.85).tense(.8).breath("1").loud("0:0 .1:1 .4:.5 .6:.9 1:0")
            .sound().pulse(17, .6).add(t.about(.5), .35, clack(t)));
        make("penguin/hurt", 3, HURT, t -> twoVoices(t, .4, "0:260 .2:390 .6:310 1:170", t.pick("eAo", "iAe", "rAo")).drive(1.7));
        make("penguin/death", 2, DEATH, t -> twoVoices(t, 1.5, "0:330 .15:370 .45:210 .8:95 1:50", "eAoum").pulse(9, .4).add(1.15, .9, t.thud(.45, 52)));
        // Before every slide: short and rising, so that it can be told from all the rest without looking.
        make("penguin/warn", 2, WARNING, t -> twoVoices(t, .7, "0:150 .5:220 1:340", "orA").pulse(21, .4).drive(2));
        make("penguin/bray", 2, WARNING + 1, t -> twoVoices(t, 1.5, "0:190 .15:300 .6:330 .85:280 1:150", "orAAo").pulse(13, .7).drive(2.5).add(0, .5, t.noise(1.4, "0:3000 .3:5600 1:2600", 1.3, "0:0 .1:1 .7:.6 1:0")).echo(1, .5));
        make("penguin/jab", 3, HURT - 1, t -> t.noise(.14, "0:1500 .5:4200 1:2400", 1.6, "0:0 .5:1 1:0").add(.1, 1, clack(t)));
    }

    /** The same call twice, the second a little sharper, so that they beat against each other. */
    private static Sound twoVoices(Take t, double seconds, String pitch, String vowels) {
        StringBuilder sharper = new StringBuilder();
        for (String point : pitch.split(" ")) {
            String[] part = point.split(":");
            sharper.append(part[0]).append(':').append(Double.parseDouble(part[1]) * 1.19).append(' ');
        }
        String loud = "0:0 .05:1 .6:.7 1:0";
        return t.voice(seconds).pitch(pitch).mouth(1.2, vowels).growl(.5).tense(.95).breath(".5").unsteady(.03).loud(loud).sound()
            .add(0, .8, t.voice(seconds).pitch(sharper.toString().trim()).mouth(1.05, vowels).growl(.35).tense(.95).breath(".4").unsteady(.03).loud(loud).sound());
    }

    /** The two halves of a long beak shut. */
    private static Sound clack(Take t) {
        return t.ring(.07, t.about(1050), "1 1.62 2.7 3.9").add(0, .8, t.noise(.03, "0:3400 1:1500", 1.4, "0:1 1:0"));
    }

    /** Something long and wet that breathes through a hole full of water: slow gurgles, a hiss with bubbles in it, and skin that slaps on mud. */
    private static void newt() {
        make("newt/ambient", 3, IDLE, t -> t.voice(1.2).pitch(t.pick("0:62 .4:84 1:50", "0:54 .6:76 1:58", "0:80 .5:58 1:46")).mouth(1.8, t.pick("muou", "ouom", "umuo")).growl(.6).tense(.4).breath("1.4").loud("0:0 .2:1 .6:.5 .8:.8 1:0").sound()
            .add(.15, .7, bubbles(t, .8, 190)));
        make("newt/hurt", 3, HURT, t -> t.voice(.45).pitch("0:210 .2:290 1:120").mouth(1.5, t.pick("iAo", "eAu", "iao")).growl(.8).tense(.8).breath("1.3").loud("0:0 .05:1 .5:.6 1:0").sound().add(.04, .5, bubbles(t, .3, 330)));
        make("newt/death", 1, DEATH, t -> t.voice(1.8).pitch("0:260 .15:220 .5:120 1:40").mouth(1.7, "iAaoum").growl(.8).tense(.6).breath("0:.8 .5:1.5 1:3").unsteady(.07).loud("0:0 .04:1 .5:.7 1:0").sound().add(.7, .7, bubbles(t, 1, 150)).add(1.2, .8, t.thud(.35, 70)));
        // Its mouth stands open for as long as this lasts.
        make("newt/gape", 2, WARNING, t -> t.noise(.6, "0:2100 .7:3600 1:1500", 1.6, "0:0 .3:.7 .95:1 1:0").pulse(38, .5).add(0, .6, t.voice(.6).pitch("0:70 1:128").mouth(1.8, "oA").growl(1).tense(.6).breath("2").loud("0:0 .8:1 1:0").sound()));
        make("newt/lash", 2, HURT, t -> t.noise(.3, "0:500 .4:2200 1:700", 1.6, "0:0 .4:1 1:0").add(.12, .9, t.thud(.2, 95)).add(.13, .5, t.noise(.12, "0:2600 1:900", 1.2, "0:1 1:0")));
        make("newt/slide", 2, WARNING - 1, t -> t.noise(.8, "0:350 .2:1100 .7:800 1:300", 1.4, "0:0 .08:1 .7:.7 1:0").pulse(30, .4).add(0, .6, bubbles(t, .7, 240)));
        // As long as its body stays bent: a rattle in the throat that climbs.
        make("newt/arch", 1, WARNING, t -> t.voice(1.2).pitch("0:48 .7:96 1:170").mouth(1.7, "uoiA").growl(1).tense(.8).breath("1.8").loud("0:0 .2:.5 .95:1 1:0").sound().pulse(21, .7).add(0, .4, t.noise(1.2, "0:900 1:4200", 1.8, "0:0 .95:1 1:0").pulse(21, .6)));
        make("newt/burst", 2, WARNING, t -> t.noise(.5, "0:4200 .2:1900 1:500", 1.1, "0:1 .3:.5 1:0").add(0, .9, t.thud(.25, 80)).add(.05, .7, bubbles(t, .5, 420)));
        make("newt/tail_off", 2, WARNING + 1, t -> t.snaps(.25, 60, 1500, "0:1 1:.2").add(0, .8, t.noise(.3, "0:800 .4:2600 1:600", 1.3, "0:0 .1:1 1:0")).add(.12, .8, t.voice(.6).pitch("0:330 .2:390 1:150").mouth(1.5, "iAo").growl(.9).tense(.9).breath("1").loud("0:0 .05:1 1:0").sound()));
        make("newt/regrow", 1, HURT, t -> bubbles(t, 1, 300).loud("0:.3 .8:1 1:0").add(.1, .5, t.voice(.9).pitch("0:70 1:190").mouth(1.7, "muoa").growl(.4).tense(.5).breath(".8").loud("0:0 .8:1 1:0").sound()));
    }

    /** A polar bear in its prime: Slow Winter's chest, but awake and angry, and the ice on it only ticks. */
    private static void iceBear() {
        make("ice_bear/ambient", 3, IDLE + 1, t -> t.voice(.95).pitch(t.pick("0:66 .3:88 1:54", "0:78 .5:60 1:70", "0:60 .6:82 1:50")).mouth(1.8, t.pick("oau", "uoa", "aou")).growl(.85).tense(.7).breath(".9")
            .loud("0:0 .1:1 .6:.6 1:0").sound().add(.3, .15, ice(t, .4, 9)));
        make("ice_bear/hurt", 3, HURT, t -> t.voice(.45).pitch("0:150 .2:225 1:96").mouth(1.6, t.pick("eAo", "aAu", "Aeo")).growl(.7).tense(.9).breath(".6").loud("0:0 .05:1 .5:.6 1:0").sound().drive(1.6).add(0, .2, ice(t, .25, 30)));
        make("ice_bear/death", 1, DEATH, t -> t.voice(2.2).pitch("0:190 .12:205 .45:105 .8:56 1:34").mouth(1.8, "AAaoum").growl(.65).tense(.75).breath("0:.6 .6:1.2 1:2.6").unsteady(.05).loud("0:0 .03:1 .45:.75 .8:.35 1:0").sound().drive(1.5)
            .add(1.7, 1, t.thud(.6, 46)).add(1.7, .35, ice(t, .7, 24)));
        // As long as the wind-up of a slide, and highest right before it lets go.
        make("ice_bear/roar", 2, WARNING + 1, t -> t.voice(1.15).pitch("0:84 .3:150 .75:172 1:80").mouth(1.7, "uAAeo").growl(.85).tense(.95).breath(".9").unsteady(.04).loud("0:0 .15:.8 .75:1 1:0").sound().drive(2.6));
        // Breaks off right before the frost comes.
        make("ice_bear/inhale", 1, WARNING, t -> t.noise(1.2, "0:560 .9:3200 1:3500", 1.8, "0:0 .4:.5 .95:1 1:0").add(0, .5, t.voice(1.1).pitch("0:62 1:124").mouth(1.8, "uoa").growl(.8).tense(.6).breath("1.8").loud("0:0 .9:1 1:0").sound()));
        make("ice_bear/breath", 2, WARNING - 1, t -> t.noise(.8, "0:7200 .3:5600 1:3400", 1.2, "0:0 .06:1 .7:.7 1:0").pulse(11, .3).add(0, .55, t.noise(.8, "0:1100 1:460", 1.3, "0:0 .1:1 1:0")).add(.05, .3, ice(t, .7, 26)));
    }

    /** An owl as tall as a man: a hoot from deep in the chest, a scream like tearing metal, and no sound at all from its wings. */
    private static void owl() {
        make("owl/hoot", 4, IDLE + 1, t -> hoot(t, .32, 175).add(t.about(.5), .75, hoot(t, .2, 165)).add(t.about(.78), 1, hoot(t, .7, 158)).echo(.5, .25));
        // Two short ones that climb: now it comes.
        make("owl/call", 2, WARNING, t -> hoot(t, .22, 205).add(.3, 1, hoot(t, .34, 262)).echo(.4, .2));
        make("owl/screech", 3, WARNING + 1, t -> t.voice(.75).pitch("0:620 .15:1180 .6:1040 1:560").mouth(.75, t.pick("iAe", "eAe", "iAi")).growl(.8).tense(1).breath("1.4").loud("0:0 .05:1 .6:.8 1:0").sound().drive(2));
        make("owl/hiss", 2, WARNING, t -> t.noise(1.2, "0:1800 .5:3000 1:4200", 1.4, "0:0 .2:.6 .85:1 1:0").pulse(17, .35).add(0, .4, t.voice(1.2).pitch("0:120 1:210").mouth(.9, "ue").growl(1).tense(.9).breath("2").loud("0:0 .8:1 1:0").sound()));
        make("owl/talons", 2, HURT, t -> t.noise(.16, "0:900 .4:2800 1:1200", 1.2, "0:0 .3:1 1:0").add(.08, .8, t.ring(.1, 1900, "1 1.7 2.6")).add(.08, .6, t.thud(.14, 120)));
        make("owl/gust", 2, HURT, t -> t.noise(.7, "0:220 .25:640 1:180", 1, "0:0 .15:1 .4:.7 1:0").add(0, .9, t.thud(.35, 62)));
        make("owl/stare", 1, WARNING, t -> t.voice(1.6).pitch("0:90 .7:150 1:310").mouth(1.2, "uoA").growl(.7).tense(.9).breath(".8").unsteady(.04).loud("0:0 .5:.5 .92:1 1:0").sound().drive(1.6).add(0, .4, hoot(t, 1.6, 120)).echo(.8, .3));
        make("owl/hurt", 3, HURT, t -> t.voice(.36).pitch("0:480 .2:820 1:360").mouth(.8, t.pick("Aer", "eAr", "iAe")).growl(.8).tense(1).breath(".9").loud("0:0 .04:1 .6:.6 1:0").sound().drive(1.8));
        make("owl/death", 2, DEATH, t -> t.voice(1.3).pitch("0:1000 .2:760 .6:320 1:110").mouth(.85, "iAeou").growl(.8).tense(.9).breath("0:.6 1:2").unsteady(.07).loud("0:0 .03:1 .5:.6 1:0").sound().drive(1.6).add(.95, .5, t.thud(.3, 80)));
    }

    /** One round note that swells and sinks. */
    private static Sound hoot(Take t, double seconds, double hertz) {
        return t.voice(seconds).pitch("0:" + hertz * .92 + " .3:" + hertz + " 1:" + hertz * .88).mouth(1.35, "uou").tense(.25).breath(".5").loud("0:0 .2:1 .7:.8 1:0").sound();
    }

    /** Clicks for finding its way, a breath that whistles as it fills up, and a scream like a blade on a whetstone. */
    private static void bat() {
        make("bat/ambient", 4, IDLE, t -> sonar(t, .8, t.number % 3 * 3 + 7).add(t.about(.35), .45, t.voice(.28).pitch("0:900 .3:1350 1:760").mouth(.62, t.pick("iei", "ieu", "eie")).growl(.5).tense(.9).breath(".8").loud("0:0 .2:1 1:0").sound()).echo(.5, .3));
        // Rises for as long as its ears open.
        make("bat/breath", 2, WARNING, t -> t.noise(1.1, "0:700 .7:2600 1:4200", 2.2, "0:0 .3:.5 .9:1 1:0").add(0, .5, t.voice(1.1).pitch("0:140 .7:330 1:620").mouth(.8, "uei").growl(.6).tense(.8).breath("1.6").loud("0:0 .8:1 1:0").sound()));
        make("bat/shriek", 3, WARNING + 2, t -> t.voice(.62).pitch(t.pick("0:1050 .1:1720 .6:1500 1:820", "0:1120 .12:1840 .5:1580 1:760")).mouth(.62, t.pick("iee", "eie", "iae")).growl(.75).tense(1).breath("1.1").loud("0:0 .04:1 .6:.8 1:0").sound().drive(2.4)
            .add(0, .5, t.voice(.5).pitch("0:430 .2:610 1:300").mouth(.8, "eAe").growl(1).tense(1).breath("1").loud("0:0 .05:1 1:0").sound().drive(2)).echo(.9, .4));
        make("bat/bounce", 2, HURT, t -> t.voice(.4).pitch("0:1500 1:700").mouth(.6, "iee").growl(.6).tense(1).breath("1").loud("0:1 .2:.6 1:0").sound().add(0, .8, t.ring(.7, 760, "1 1.6 2.4 3.3")).echo(1.1, .5));
        make("bat/wings", 3, HURT - 2, t -> t.noise(.34, "0:240 .3:900 1:260", 1.1, "0:0 .25:1 .6:.4 1:0").add(.12, .5, t.snaps(.08, 40, 900, "0:1 1:0")));
        make("bat/clap", 2, HURT + 1, t -> t.noise(.14, "0:500 .5:1600 1:700", 1, "0:0 .8:1 1:0").add(.12, 1, t.snaps(.05, 160, 1500, "0:1 1:0")).add(.12, 1, t.thud(.3, 88)).add(.13, .5, t.noise(.4, "0:900 1:220", 1, "0:1 1:0")));
        make("bat/thud", 2, HURT + 1, t -> t.thud(.5, 58).add(0, .7, t.snaps(.35, 45, 1300, "0:1 1:0")).add(.02, .4, t.ring(.2, 1700, "1 1.7 2.6")));
        make("bat/hurt", 3, HURT, t -> t.voice(.32).pitch("0:900 .2:1480 1:640").mouth(.62, t.pick("iAe", "eie", "iea")).growl(.8).tense(1).breath(".9").loud("0:0 .04:1 .6:.6 1:0").sound().drive(1.8));
        make("bat/death", 2, DEATH, t -> t.voice(1.3).pitch("0:1500 .2:1250 .6:560 1:190").mouth(.7, "ieAou").growl(.8).tense(.9).breath("0:.6 1:2").unsteady(.07).loud("0:0 .03:1 .5:.6 1:0").sound().drive(1.6).add(1.0, .6, t.thud(.3, 80)).add(1.05, .4, sonar(t, .4, 5)));
    }

    /** Short clicks that follow each other faster and faster. */
    private static Sound sonar(Take t, double seconds, int count) {
        Sound all = t.silence(seconds);
        for (int i = 0; i < count; i++) all.add(seconds * Math.sqrt(i / (double) count) + .001, t.about(.7), t.ring(.03, t.about(3300 + i * 90), "1 1.4 2.1"));
        return all;
    }

    /** No voice at all, only air through a hard shell, joints that click, and dry thread. */
    private static void webSpider() {
        make("web_spider/ambient", 3, IDLE, t -> clicks(t, .7, t.pick("0:14 .5:30 1:10", "0:26 .4:8 1:22", "0:10 1:32")).add(.15, .35, t.noise(.6, "0:900 .5:1500 1:700", 2, "0:0 .4:1 1:0").pulse(31, .7)));
        make("web_spider/hurt", 3, HURT, t -> t.noise(.36, "0:2300 .2:3900 1:1300", 1.8, "0:0 .05:1 .5:.5 1:0").pulse(54, .7).add(0, .6, t.voice(.34).pitch("0:260 .2:390 1:170").mouth(.8, t.pick("iea", "eia", "iae")).growl(1).tense(.9).breath("2").loud("0:0 .06:1 1:0").sound()).add(.04, .6, clicks(t, .25, "50")));
        make("web_spider/death", 1, DEATH, t -> t.noise(1.5, "0:3600 .3:2400 1:500", 1.6, "0:0 .04:1 .5:.5 1:0").pulse(38, .7).add(0, .6, t.voice(1.3).pitch("0:420 .3:260 1:70").mouth(.85, "ieaou").growl(1).tense(.8).breath("0:1.5 1:4").loud("0:0 .05:1 .6:.5 1:0").sound()).add(.7, .8, clicks(t, .9, "0:40 1:7")).add(1.1, .6, t.thud(.35, 80)));
        make("web_spider/step", 3, IDLE - 5, t -> clicks(t, .2, "28"));
        make("web_spider/hiss", 2, WARNING, t -> t.noise(.65, "0:1700 .7:4300 1:3000", 1.5, "0:0 .2:.6 .85:1 1:0").pulse(46, .45).add(0, .4, clicks(t, .6, "0:12 1:46")));
        make("web_spider/bite", 2, HURT + 1, t -> t.snaps(.09, 90, 1500, "0:1 1:0").add(.02, .9, t.thud(.2, 120)).add(.03, .5, t.noise(.12, "0:2600 1:700", 1.4, "0:1 1:0")));
        // The shell creaks like a rope as it bends its legs.
        make("web_spider/crouch", 2, WARNING - 1, t -> t.snaps(.7, 34, 620, "0:.3 .9:1 1:0").add(0, .6, t.noise(.7, "0:300 1:900", 3, "0:0 .8:1 1:0").pulse(19, .8)));
        make("web_spider/leap", 2, HURT + 1, t -> t.noise(.42, "0:600 .25:2900 1:800", 1.4, "0:0 .15:1 1:0").add(0, .6, clicks(t, .15, "60")).add(0, .5, t.thud(.2, 90)));
        make("web_spider/rear", 2, WARNING, t -> t.voice(.85).pitch("0:120 .6:240 1:330").mouth(.9, "uei").growl(1).tense(.9).breath("0:1 1:3").loud("0:0 .3:.6 .9:1 1:0").sound().add(0, .7, clicks(t, .8, "0:10 1:58")));
        make("web_spider/thread", 2, HURT, t -> t.noise(.4, "0:900 .2:5200 1:2300", 2.2, "0:0 .1:1 .5:.5 1:0").add(.02, .3, t.ring(.35, 620, "1 2.02 3.05")));
        make("web_spider/taut", 2, WARNING - 2, t -> t.snaps(.5, 46, 900, "0:.4 .5:1 1:.2").add(0, .6, t.ring(.5, t.about(210), "1 2.01 3.03 4.1")));
        make("web_spider/snap", 2, WARNING + 1, t -> t.noise(.12, "0:5200 1:1400", 1.2, "0:1 1:0").add(0, 1, t.ring(.55, 330, "1 2.02 3.06 4.2")).add(.01, .7, t.thud(.12, 190)));
        make("web_spider/spin", 2, WARNING - 2, t -> t.noise(.7, "0:1500 1:3600", 3, "0:0 .3:.7 .9:1 1:0").pulse(27, .9).add(0, .4, clicks(t, .65, "24")));
        make("web_spider/brood", 1, WARNING, t -> clicks(t, 1.3, "0:14 1:110").loud("0:.3 .9:1 1:0").add(0, .6, t.noise(1.3, "0:700 .8:2600 1:3400", 2, "0:0 .8:1 1:0").pulse(61, .8)));
    }

    /** Joints and jaws that tick. @param rate how many in a second, as a curve */
    private static Sound clicks(Take t, double seconds, String rate) {
        Curve often = Curve.of(rate);
        Sound all = t.silence(seconds);
        for (double at = .001; at < seconds - .03; at += t.about(1 / often.at(at / seconds))) all.add(at, t.about(.7), t.noise(.018, "" + t.about(2500), 3, "0:1 1:0"));
        return all;
    }

    /** A scorpion has no voice. It rubs its legs against its shell, hisses through eight slits, and its armour clicks. */
    private static void scorpion() {
        make("scorpion/ambient", 4, IDLE, t -> chirr(t, t.pick(.7, .5, .9, .6), t.pick(34, 46, 28, 40), 2300).loud(t.pick("0:0 .3:1 .7:.8 1:0", "0:0 .2:1 .5:.2 .7:.9 1:0", "0:0 .6:1 1:0", "0:0 .15:1 1:0")));
        make("scorpion/step", 3, IDLE - 4, t -> t.snaps(.16, 45, 2900, "0:1 1:.6").add(.01, .5, t.ring(.04, t.about(1900), "1 1.7 2.9")));
        make("scorpion/hurt", 3, HURT, t -> t.noise(.36, "0:4200 .2:6200 1:2600", 1.4, "0:0 .05:1 .4:.6 1:0").pulse(52, .7).add(0, .8, t.ring(.12, t.about(980), "1 1.62 2.7 4.1"))
            .add(.01, .7, t.voice(.3).pitch("0:300 .2:520 1:190").mouth(.7, t.pick("ieA", "eAr", "iAr")).growl(1).tense(1).breath("2.5").loud("0:0 .06:1 1:0").sound()));
        make("scorpion/death", 2, DEATH, t -> chirr(t, 1.3, 42, 2600).loud("0:1 .4:.8 .8:.2 1:0").add(0, .9, t.voice(1.2).pitch("0:420 .15:560 .5:240 1:70").mouth(.8, "ieArm").growl(1).tense(.9).breath("0:1.5 1:4").unsteady(.08).loud("0:0 .04:1 .5:.6 1:0").sound())
            .add(1.0, .7, t.thud(.3, 80)).add(1.0, .6, t.snaps(.4, 26, 1900, "0:1 1:.1")));
        // Two hard edges meet, and the shell of the hand rings after them.
        make("scorpion/snip", 3, HURT, t -> t.noise(.05, "0:3400 1:1100", 1.2, "0:1 .3:.5 1:0").add(0, .9, t.ring(.13, t.about(760), "1 1.53 2.6 3.9")).add(.07, .8, t.ring(.09, t.about(1050), "1 1.7 2.8")).add(0, .5, t.thud(.12, 150)));
        make("scorpion/rattle", 2, WARNING, t -> chirr(t, .75, 58, 3000).loud("0:.2 .7:1 1:0").add(0, .6, t.noise(.75, "0:3800 1:7000", 1.5, "0:0 .8:1 1:0")));
        make("scorpion/sting", 2, HURT + 1, t -> t.noise(.16, "0:900 .5:3800 1:1500", 2, "0:0 .5:1 1:0").add(.09, 1, t.thud(.22, 120)).add(.1, .7, t.ring(.1, 1350, "1 1.8 3.1")));
        make("scorpion/venom", 2, WARNING, t -> t.noise(.75, "0:2200 .15:6200 1:3400", 1.1, "0:0 .06:1 .6:.6 1:0").add(.02, .5, bubbles(t, .6, 420)));
        make("scorpion/erupt", 2, WARNING + 1, t -> t.thud(.6, 55).add(0, .9, t.noise(1, "0:700 .2:2600 1:1500", .8, "0:1 .3:.6 1:0")).add(.05, .5, chirr(t, .6, 50, 2600)).overtones(.6));
        make("scorpion/flooded", 2, WARNING, t -> bubbles(t, .9, 330).add(.1, .9, t.noise(.8, "0:5200 .4:3000 1:5600", 1.6, "0:0 .1:1 .4:.3 .6:1 1:0").pulse(19, .8)));
    }

    /** Ridges drawn over a comb. @param strokes in a second; @param hertz of the shell that sings with them */
    private static Sound chirr(Take t, double seconds, double strokes, double hertz) {
        Sound all = t.silence(seconds + .05);
        for (double at = 0; at < seconds; at += 1 / t.about(strokes)) {
            all.add(at, t.about(.7), t.ring(.035, t.about(hertz), "1 1.36 2.1 3.3")).add(at, .35, t.noise(.018, "" + t.about(hertz * 1.8), 1.6, "0:1 1:0"));
        }
        return all;
    }

    /** A lemur: it mews through its nose like a cat with a cold, and screeches when it is angry. The rest is the whip of its tail, and light that rings. */
    private static void switchtail() {
        make("switchtail/ambient", 4, IDLE, t -> t.voice(t.pick(.42, .6)).pitch(t.pick("0:520 .4:760 1:470", "0:610 .3:560 .7:820 1:640", "0:480 .6:690 1:430")).mouth(.62, t.pick("mieu", "meau", "miau")).growl(.12).tense(.55).breath(".4").loud("0:0 .2:1 .6:.8 1:0").sound());
        make("switchtail/hurt", 3, HURT, t -> t.voice(.36).pitch("0:820 .15:1280 .6:930 1:600").mouth(.6, t.pick("eAu", "iAe", "Aeu")).growl(.65).tense(.95).breath(".5").loud("0:0 .05:1 .5:.7 1:0").sound());
        make("switchtail/death", 2, DEATH, t -> t.voice(1.2).pitch("0:1180 .15:1340 .45:860 .7:560 1:240").mouth(.64, "iAeaum").growl(.45).tense(.7).breath("0:.4 1:2").unsteady(.05).loud("0:0 .04:1 .5:.6 1:0").sound().add(.75, .35, glass(t, .7, 900)));
        make("switchtail/attack", 3, WARNING, t -> t.voice(.55).pitch("0:700 .3:1240 .7:1380 1:900").mouth(.66, t.pick("eAAe", "iAAu")).growl(.95).tense(1).breath(".7").loud("0:0 .1:.8 .6:1 1:0").sound().drive(1.8));
        // A whip: the air first, then the tip.
        make("switchtail/crack", 2, HURT + 1, t -> t.noise(.12, "0:700 1:3200", 1.5, "0:0 1:1").add(.11, 1, t.noise(.09, "0:5200 1:1600", 1.1, "0:1 .3:.4 1:0")).add(.115, .6, t.thud(.18, 120)));
        // As long as the wind-up of a trade, and it breaks off when the two are gone.
        make("switchtail/tremble", 1, WARNING, t -> t.voice(1.4).pitch("0:380 .7:760 1:1180").mouth(.6, "mui").growl(.3).tense(.6).breath(".8").loud("0:0 .3:.5 .95:1 1:0").sound().pulse(17, .7).add(0, .4, t.noise(1.4, "0:900 1:3600", 2, "0:0 .9:1 1:0")));
        make("switchtail/trade", 2, HURT + 1, t -> t.noise(.22, "0:3400 .4:900 1:2600", 1.4, "0:1 .4:.3 .7:.8 1:0").add(.01, .7, t.thud(.2, 150)).add(.03, .5, glass(t, .5, 1250)));
        make("switchtail/ring_ready", 2, IDLE + 2, t -> glass(t, .5, 1050).add(.06, .8, glass(t, .5, 1570)));
        make("switchtail/ring_snap", 2, HURT, t -> t.noise(.08, "0:4200 1:900", 1.2, "0:1 1:0").add(.02, .9, t.thud(.2, 170)).add(.02, .7, glass(t, .4, 760)));
    }

    /** Light that sounds like a glass that somebody has touched. */
    private static Sound glass(Take t, double seconds, double pitch) {
        return t.ring(seconds, t.about(pitch), "1 2.01 3.9");
    }

    /** Real dart frogs trill like crickets. This one has the body of a wolf, so the trill is slow enough to hear each click in it. */
    private static void dartfrog() {
        make("dart_frog/ambient", 4, IDLE + 1, t -> t.voice(t.pick(.7, .95, .55, .8)).pitch(t.pick("0:210 .5:255 1:235", "0:240 1:200", "0:190 .8:270 1:260", "0:225 .3:205 1:250")).mouth(.95, t.pick("ie", "eie", "ei", "iei"))
            .tense(.95).growl(.2).breath(".2").loud("0:0 .15:.8 .8:1 1:0").sound().pulse(t.pick(17, 21, 15, 19), .95).echo(.3, .3));
        make("dart_frog/hurt", 3, HURT, t -> t.voice(.32).pitch("0:330 .25:480 1:190").mouth(.95, t.pick("iAe", "eAi", "iAi")).growl(.6).tense(.95).breath(".4").loud("0:0 .05:1 .6:.7 1:0").sound().add(0, .4, bubbles(t, .15, 500)));
        make("dart_frog/death", 1, DEATH, t -> t.voice(1.4).pitch("0:460 .12:520 .5:210 1:70").mouth(1.1, "iAeou").growl(.6).tense(.8).breath("0:.4 1:2").unsteady(.05).loud("0:0 .04:1 .5:.7 1:0").sound().pulse(13, .5).add(1.15, .8, t.thud(.35, 70)));
        make("dart_frog/gulp", 2, WARNING - 1, t -> t.voice(.35).pitch("0:95 .6:170 1:240").mouth(1.3, "muo").tense(.8).growl(.3).breath(".4").loud("0:0 .3:.7 .85:1 1:0").sound().add(.12, .5, bubbles(t, .16, 380)));
        make("dart_frog/spit", 3, HURT, t -> t.noise(.2, "0:1300 .25:4200 1:1900", 1.8, "0:0 .08:1 .4:.4 1:0").add(0, .7, t.voice(.1).pitch("0:260 1:140").mouth(1, "ue").tense(.9).breath("1").loud("0:1 1:0").sound()));
        make("dart_frog/leap", 2, HURT - 1, t -> t.voice(.3).pitch("0:170 1:330").mouth(1.1, "oi").growl(.5).tense(.85).breath(".6").loud("0:0 .2:1 1:0").sound().add(.05, .5, t.noise(.35, "0:350 .4:1100 1:500", 1.2, "0:0 .3:1 1:0")));
        make("dart_frog/lash", 2, HURT + 1, t -> t.noise(.24, "0:600 .5:3400 1:1500", 2.2, "0:0 .5:1 1:0").add(.13, .8, t.snaps(.06, 90, 2100, "0:1 1:0")).add(.02, .5, bubbles(t, .15, 450)));
        // As long as the wind-up of the spray, 1.8 seconds: air is pumped in, gulp by gulp, and the skin creaks higher and higher.
        make("dart_frog/swell", 1, WARNING + 1, t -> t.voice(1.8).pitch("0:80 .25:120 .3:105 .5:165 .55:145 .75:235 .8:210 1:340").mouth(1.3, "muouo").tense(.95).growl(.3).breath(".4").loud("0:0 .1:.5 .6:.8 .97:1 1:0").sound().pulse(9, .4)
            .add(.6, .4, t.noise(1.2, "0:700 1:2600", 3, "0:0 .9:1 1:0")));
        make("dart_frog/burst", 1, HURT + 2, t -> t.thud(.25, 120).add(0, 1, t.noise(.3, "0:3800 .3:1500 1:500", 1.1, "0:1 .3:.6 1:0")).add(.06, .9, bubbles(t, .5, 520)));
        make("dart_frog/bones", 2, WARNING, t -> t.snaps(.6, 24, 1500, "0:.4 .7:1 1:.2").add(0, .7, t.voice(.65).pitch("0:120 1:210").mouth(1.1, "oe").growl(.9).tense(.8).breath("1").loud("0:0 .7:1 1:0").sound()));
    }

    /** The Inkhook: wet clicks of a hard beak, a gurgle in a tight throat, and a shriek like a wet finger on glass. */
    private static void squid() {
        make("squid/ambient", 3, IDLE, t -> t.voice(1.1).pitch(t.pick("0:92 .4:120 1:74", "0:110 .6:80 1:98")).mouth(1.5, t.pick("uou", "oum", "muo")).growl(.8).tense(.5).breath("1.2").loud("0:0 .2:1 .6:.6 1:0").sound().add(.1, .7, bubbles(t, .9, 260)).add(t.about(.6), .7, beak(t, 3, .09)));
        make("squid/hurt", 3, HURT, t -> t.voice(.45).pitch("0:340 .2:560 1:190").mouth(1.1, t.pick("eAu", "iAo", "Aeu")).growl(.8).tense(.9).breath(".9").loud("0:0 .05:1 .5:.6 1:0").sound().drive(1.6).add(.05, .6, bubbles(t, .35, 340)));
        make("squid/death", 1, DEATH, t -> t.voice(2.2).pitch("0:620 .12:700 .4:260 1:52").mouth(1.3, "iAeoum").growl(.8).tense(.8).breath("0:.5 1:2.6").unsteady(.07).loud("0:0 .04:1 .5:.7 1:0").sound().drive(1.5).add(.8, .8, bubbles(t, 1.5, 170)).add(1.7, .5, beak(t, 3, .16)));
        // The beak clatters faster and faster until the blow comes.
        make("squid/warn", 2, WARNING, t -> beak(t, 9, .075).add(0, .7, t.voice(.8).pitch("0:80 1:190").mouth(1.4, "uoA").growl(1).tense(.9).breath("1").loud("0:0 .9:1 1:0").sound()));
        make("squid/swell", 2, WARNING, t -> t.noise(.95, "0:300 .9:1500 1:1700", 1.8, "0:0 .4:.5 .95:1 1:0").add(0, .8, bubbles(t, .9, 420)).add(0, .5, t.voice(.95).pitch("0:70 1:210").mouth(1.5, "mu").growl(.7).tense(.7).breath("1").loud("0:0 .9:1 1:0").sound()));
        make("squid/jet", 2, WARNING, t -> t.noise(.6, "0:700 .1:3600 1:900", 1.3, "0:0 .05:1 .5:.5 1:0").add(.05, .5, bubbles(t, .5, 520)));
        make("squid/shriek", 2, WARNING + 1, t -> t.voice(.9).pitch("0:700 .15:1450 .5:1250 1:480").mouth(.9, "iAie").growl(.85).tense(1).breath(".8").unsteady(.06).loud("0:0 .04:1 .7:.8 1:0").sound().drive(2.2).add(.3, .4, bubbles(t, .6, 380)));
    }

    /** A hard beak that clatters. @param apart seconds between the first two claps; each gap is a little shorter than the last */
    private static Sound beak(Take t, int claps, double apart) {
        Sound all = t.silence(.1);
        double at = .001;
        for (int i = 0; i < claps; i++, at += t.about(apart * Math.pow(.93, i))) {
            all.add(at, t.about(.8), t.ring(.06, t.about(980), "1 1.62 2.7")).add(at, .5, t.noise(.03, "0:2400 1:900", 1.4, "0:1 1:0"));
        }
        return all;
    }

    private Recipes() {}

    /** A beetle has no throat. It rasps its wing cases against its belly, clicks, and grinds whatever is between its jaws. */
    private static void rockBeetle() {
        make("rock_beetle/ambient", 4, IDLE, t -> rasp(t, t.pick(.5, .8), t.pick(34, 26, 40), 1500).add(t.about(.55), .5, rasp(t, .25, 44, 1900)).add(0, .35, t.voice(.8).pitch("0:44 .5:56 1:38").mouth(2, "um").growl(.8).tense(.6).breath("1.4").loud("0:0 .3:1 1:0").sound()));
        make("rock_beetle/hurt", 3, HURT, t -> rasp(t, .4, 62, 2300).loud("0:.6 .1:1 1:0").add(0, .8, t.voice(.4).pitch("0:120 .2:190 1:74").mouth(1.5, t.pick("iAe", "eAi", "iAr")).growl(1).tense(1).breath(".9").unsteady(.08).loud("0:0 .05:1 .5:.6 1:0").sound().drive(2)).add(0, .4, t.snaps(.12, 60, 900, "0:1 1:0")));
        make("rock_beetle/death", 1, DEATH, t -> rasp(t, 1.7, 50, 2000).loud("0:1 .5:.6 1:0").add(0, .9, t.voice(1.8).pitch("0:170 .15:210 .5:90 1:30").mouth(1.7, "iAerum").growl(1).tense(.9).breath("0:.6 1:2").unsteady(.08).loud("0:0 .04:1 .5:.6 1:0").sound().drive(1.8))
            .add(.65, .9, t.thud(.5, 56)).add(1.1, .5, t.snaps(.8, 14, 1300, "0:1 1:.2")));
        // Two hard edges that meet, and the head that shakes with it.
        make("rock_beetle/snap", 2, HURT + 1, t -> t.ring(.22, 520, "1 1.7 2.9 4.1").add(0, .9, t.thud(.22, 110)).add(0, .8, t.noise(.06, "0:3200 1:1200", 1.2, "0:1 1:0")));
        make("rock_beetle/chew", 3, HURT - 1, t -> t.snaps(.32, 70, 760, "0:.5 .3:1 .5:.3 .7:1 1:0").add(0, .5, t.noise(.32, "0:420 .5:700 1:380", 1.4, "0:.3 .3:1 .5:.2 .75:1 1:0").pulse(38, .8)).add(.02, .3, t.ring(.1, 640, "1 1.9 3.1")));
        make("rock_beetle/spew", 2, WARNING, t -> t.voice(.6).pitch("0:70 .25:150 1:58").mouth(1.8, "uAAo").growl(1).tense(1).breath("1.6").loud("0:0 .08:1 .5:.7 1:0").sound().drive(2.4).add(.04, .7, t.snaps(.4, 60, 1000, "0:1 1:0")));
        make("rock_beetle/choke", 2, WARNING, t -> t.voice(.35).pitch("0:90 1:210").mouth(1.6, "moe").growl(1).tense(1).breath("1").loud("0:0 .3:1 .8:.9 1:0").sound().add(.42, .9, t.voice(.4).pitch("0:80 .4:120 1:50").mouth(1.6, "euo").growl(1).tense(.9).breath("1.6").loud("0:0 .1:1 1:0").sound()).add(.2, .6, t.snaps(.6, 24, 820, "0:1 1:.3")).drive(1.6));
        make("rock_beetle/wings", 2, WARNING - 1, t -> t.voice(1.05).pitch("0:52 .25:96 .8:104 1:70").mouth(1.1, "ruur").tense(1).growl(.4).breath("1.2").loud("0:0 .2:1 .85:1 1:0").sound().add(0, .4, t.noise(1, "0:900 .3:1700 1:1000", 1.2, "0:0 .2:1 .85:.9 1:0").pulse(52, .8)).add(0, .5, t.snaps(.08, 60, 1500, "0:1 1:0")));
        // Rock under strain, before it gives.
        make("rock_beetle/strain", 2, WARNING - 1, t -> t.voice(1).pitch("0:24 .6:38 1:72").mouth(2.2, "rorA").tense(1).growl(.3).breath(".4").unsteady(.12).loud("0:.2 .8:1 1:0").sound().overtones(1.5).add(.2, .5, t.snaps(.8, 22, 1700, "0:.2 1:1")));
    }

    /** A file drawn over a hard edge. @param teeth how many it passes in a second */
    private static Sound rasp(Take t, double seconds, double teeth, double hertz) {
        return t.noise(seconds, "0:" + hertz * .8 + " .4:" + hertz * 1.2 + " 1:" + hertz * .7, 2.6, "0:0 .15:1 .7:.7 1:0").pulse(teeth, .95);
    }
}
