package se.pedramfk.games.wizark;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;

/** Small, pixel-aligned actors and effects packed into one texture at startup. */
final class GroveArt implements Disposable {
    enum Icon {
        BRIAR(30, 26), WISP(26, 32), WARDEN(56, 60), COIN(14, 14), HEALTH(14, 18),
        MANA(14, 18), BOLT(18, 18), EMBER(18, 18), SHADOW(24, 8), SPARK(9, 9),
        BRIAR_KING(42, 40), STORM_OWL(46, 42), SUN_SCORPION(48, 40), FROST_QUEEN(46, 52),
        RAM(32, 28), MOTH(30, 30), BLOOM(30, 32), FEATHER(20, 14), SHARD(18, 14),
        WALLCHY(50, 44), SWAMPY(48, 40), MORLO(50, 44), TORRO(52, 48),
        BELLMAW(50, 46), HEXFOX(50, 44), ASTRALIS(50, 52), ECLIPSE(60, 60),
        TURRET(28, 32), ARROW(20, 10),
        CINDERBUG(28, 28), HAWKEYE(34, 32), MENDER(28, 34), RIMEHORN(36, 34),
        CHECK(12, 10), SENTRY(32, 42);

        final int width, height;

        Icon(int width, int height) {
            this.width = width;
            this.height = height;
        }
    }

    private static final int FRAMES = 4;
    private final TextureRegion[][] frames = new TextureRegion[Icon.values().length][FRAMES];
    private final Texture texture;

    GroveArt() {
        int width = 0;
        int height = 0;
        for (Icon icon : Icon.values()) {
            width = Math.max(width, icon.width * FRAMES);
            height += icon.height;
        }
        Pixmap atlas = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        atlas.setBlending(Pixmap.Blending.None);
        int y = 0;
        for (Icon icon : Icon.values()) {
            Pixmap tile = new Pixmap(icon.width, icon.height, Pixmap.Format.RGBA8888);
            tile.setBlending(Pixmap.Blending.None);
            for (int i = 0; i < FRAMES; i++) {
                tile.setColor(0);
                tile.fill();
                paint(tile, icon, i);
                atlas.drawPixmap(tile, i * icon.width, y);
            }
            tile.dispose();
            y += icon.height;
        }
        texture = new Texture(atlas);
        atlas.dispose();
        y = 0;
        for (Icon icon : Icon.values()) {
            for (int i = 0; i < FRAMES; i++) {
                frames[icon.ordinal()][i] = new TextureRegion(texture, i * icon.width, y, icon.width, icon.height);
            }
            y += icon.height;
        }
    }

    TextureRegion get(Icon icon, float time) {
        return frames[icon.ordinal()][(int) (time * 8) & (FRAMES - 1)];
    }

    @Override
    public void dispose() {
        texture.dispose();
    }

    // Outline, bark, foliage, fire, amethyst, ice, steel, rose, storm, amber.
    private static final String INK = "#:btTdgGlLroywvpPsaciufFhHxAnNm";
    private static final int[] COLORS = {
        0x151527ff, 0x32304aff, 0x532e37ff, 0x975143ff, 0xd98957ff,
        0x193842ff, 0x286357ff, 0x50965aff, 0x9acf62ff, 0xdaf990ff,
        0xc5354aff, 0xff743dff, 0xffcd46ff, 0xfffcd3ff,
        0x422669ff, 0x7546bbff, 0xba6afaff, 0xf8a9ffff,
        0x2963b8ff, 0x41c7f7ff, 0xbafaffff,
        0x484966ff, 0x818ba6ff, 0xc3d1dcff,
        0x982966ff, 0xf3558aff, 0xffb5c5ff,
        0x213566ff, 0xad5726ff, 0xe89933ff, 0x83f7d1ff
    };

    /** Mirror each layer across the sprite axis. Lift alternating feet or hands on each stride. */
    private static void layer(Pixmap p, int x, int y, int stride, String... rows) {
        stamp(p, x, y, stride, true, rows);
    }

    private static void stamp(Pixmap p, int x, int y, int stride, boolean mirrored, String... rows) {
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < rows[j].length(); i++) {
                char c = rows[j].charAt(i);
                if (c == ' ') continue;
                int color = COLORS[INK.indexOf(c)];
                p.drawPixel(x + i, y + j + Math.min(stride, 0), color);
                if (mirrored) p.drawPixel(p.getWidth() - x - i - 1, y + j - Math.max(stride, 0), color);
            }
        }
    }

    private static void paint(Pixmap p, Icon icon, int frame) {
        int stride = frame == 0 ? 1 : frame == 2 ? -1 : 0;
        int bob = frame % 2;
        switch (icon) {
            case SENTRY:
                layer(p, 0, 0, 0,
                        "               #",
                        "              #y",
                        "             #yw",
                        "            #yww",
                        "           #nyww",
                        "          #Noyyw",
                        "           #noyy",
                        "   ######   #noy",
                        "  #FFFFFF#   #no",
                        "  #FfffFu#    ##",
                        "  #Ffffu#  #####",
                        "  #Ffffu###FFFFF",
                        "  #Ffffu:Ffffffu",
                        "  #fuuuufuuuuuu:",
                        "  #yyyyyyyyyyyyy",
                        "   #nNNNNNNNNNNN",
                        "    ##uuuuuuuuuu",
                        "     #Fffffu:fff",
                        "     #Fffffu:fff",
                        "     #uuuuuuuuuu",
                        "     #Ffu:fffu##",
                        "     #Ffu:fff#Ny",
                        "     #Ffu:ffu#ny",
                        "     #uuuuuu:#ny",
                        "     #Fffffu:#ny",
                        "     #Fffffu:#ny",
                        "     #Fffffu:###",
                        "     #uuuuuuuuuu",
                        "     #Ffu:ffffff",
                        "     #Ffu:ffffff",
                        "    ##uuuuuuuuuu",
                        "   #Ffffffffffff",
                        "   #fuuuuuuuuuuu",
                        "  ##NNNNNNNNNNNN",
                        " #Fyyyyyyyyyyyyy",
                        " #Ffffffffffffff",
                        " #ffuuuu:uuuuuuu",
                        "#FFFffffffffffff",
                        "#uuuuuuuuuuuuuuu",
                        "################");
                p.setColor(bob == 0 ? 0xfffcdeff : 0xffd64bff);
                p.fillCircle(15, 5, 2);
                break;
            case CHECK:
                stamp(p, 0, 0, 0, false,
                        "         ## ",
                        "        #mm#",
                        "       #mmm#",
                        " ##   #mmm# ",
                        "#mm# #mmm#  ",
                        "#mmm#mmm#   ",
                        " #mmmmm#    ",
                        "  #mmm#     ",
                        "   #m#      ",
                        "    #       ");
                break;
            case BRIAR:
                layer(p, 4, 19, stride * 2,
                        "  ##btb###",
                        "  #tTb#",
                        " #ttb#",
                        "#Tttb#",
                        "#t#bb#",
                        "## ##");
                layer(p, 0, bob, 0,
                        "         #",
                        "         ##",
                        "         #l##",
                        "   ##    #LlG##",
                        "   #l## ##llGGg",
                        "   #LlG#glGGglG",
                        "#   #lGglGGdglG",
                        "##  #GGgggGdlGG",
                        "#L###gGdgggGGgd",
                        "#GlGgddgGgGgdgg",
                        " #lGgdddgLLlGgd",
                        "  #Ggd###gGlGd#",
                        "###gd#:::##gg##",
                        "#llg##r####d#:#",
                        " #Gd##oyr######",
                        "  #d##ywwy####:",
                        " ##gd#royy####b",
                        " #lGd##rr###:#t",
                        "#llGgd####T##tb",
                        "##ggGGd#b#w#bb#",
                        " #d###dgdt#bb##",
                        " ##  ##dgddb#:#",
                        "       ########");
                break;
            case WISP:
                layer(p, 0, 2 - stride, 0,
                        "         #",
                        "         ##",
                        "         #P##",
                        "         #sPp",
                        "       # #sPp",
                        "      ## #PsP",
                        "      #P##PPp",
                        "     #PsPPPpp",
                        "  #  #sPPpp::",
                        "  ## #PPpv:::",
                        "  #P##Pp::###",
                        "  #sPPp:#r###",
                        "  #PPp:##yyo#",
                        "   #pv:##wwy#",
                        "  ##pv:##oyy#",
                        " #pPpv::#####",
                        "#psPppv::###v",
                        "#PP##ppvv::vP",
                        "#p# #vppvvvPs",
                        "##  #vpPppvPs",
                        "    #pPsPppvP",
                        "   #pPP##vpvv",
                        "   #p##  #vpP",
                        "   ##    #pPp",
                        "        #pPp#",
                        "        #p##",
                        "        ##");
                break;
            case WARDEN:
                warden(p, stride, bob);
                break;
            case BRIAR_KING:
                briarKing(p, stride, bob);
                break;
            case STORM_OWL:
                stormOwl(p, stride, bob);
                break;
            case SUN_SCORPION:
                sunScorpion(p, stride, bob);
                break;
            case FROST_QUEEN:
                frostQueen(p, stride, bob);
                break;
            case WALLCHY:
                wallchy(p, stride, bob);
                break;
            case SWAMPY:
                swampy(p, stride, bob);
                break;
            case MORLO:
                morlo(p, stride, bob);
                break;
            case TORRO:
                torro(p, stride, bob);
                break;
            case BELLMAW:
                bellmaw(p, stride, bob);
                break;
            case HEXFOX:
                hexfox(p, stride, bob);
                break;
            case ASTRALIS:
                astralis(p, stride, bob);
                break;
            case ECLIPSE:
                eclipse(p, stride, bob);
                break;
            case TURRET:
                turret(p, bob);
                break;
            case ARROW:
                stamp(p, 0, 1, 0, false,
                        "##           ##",
                        "#y##         #F##",
                        " #oy##########FFf##",
                        "  #yyNNnnNTTTTnNyyw#",
                        " #ro##########uuu##",
                        "#r##         #f##",
                        "##           ##");
                break;
            case RAM:
                ram(p, stride, bob);
                break;
            case MOTH:
                moth(p, stride, bob);
                break;
            case BLOOM:
                bloom(p, stride);
                break;
            case CINDERBUG:
                cinderbug(p, stride, bob);
                break;
            case HAWKEYE:
                hawkeye(p, stride, bob);
                break;
            case MENDER:
                mender(p, stride, bob);
                break;
            case RIMEHORN:
                rimehorn(p, stride, bob);
                break;
            case COIN:
                coin(p, frame);
                break;
            case HEALTH:
            case MANA:
                potion(p, icon == Icon.HEALTH, frame);
                break;
            case BOLT:
            case EMBER:
                orb(p, icon == Icon.BOLT, bob);
                break;
            case FEATHER:
                stamp(p, 0, 1 + bob, 0, false,
                        "        #########",
                        "      ##yww#wwyy##",
                        "    ##wy#ww#yyyo##",
                        "   #owwy#yyyyooor#",
                        "  #royyyyooorrr##",
                        "##owwwwwwwwwwwwwwww#",
                        "  ##rrroooooooyy##",
                        "   #oorooyy#yyy##",
                        "    #yy#yyy#oo#",
                        "     #y#oo###",
                        "      ####");
                break;
            case SHARD:
                stamp(p, 0, 1 + bob, 0, false,
                        "      ##",
                        "    ##ss##",
                        "   #sswwss##",
                        "  #Pwwwwwwss##",
                        " #PwwssPPPPPss##",
                        "#hssswwwwwwwwwww##",
                        " #HvPPPPssssss##",
                        "  #HhppvPPss##",
                        "   #HpvvPP##",
                        "    ##hh##",
                        "      ##");
                break;
            case SHADOW:
                p.setColor(0x1211295c);
                p.fillRectangle(0, 2, 24, 4);
                p.fillRectangle(3, 1, 18, 6);
                p.fillRectangle(7, 0, 10, 8);
                break;
            case SPARK:
                p.setColor(0xffffff85);
                p.fillCircle(4, 4, 2);
                p.setColor(0xffffffff);
                p.drawLine(4, bob, 4, 8 - bob);
                p.drawLine(1 - bob, 4, 7 + bob, 4);
                break;
        }
    }

    private static void cinderbug(Pixmap p, int stride, int bob) {
        layer(p, 0, 15, 2 * stride,
                "   ##  #bb#",
                "  #tT##tb#",
                " #tb#tbb#",
                " #b# #tTb#",
                " ## #Ttbb#",
                "   #tb##tb#",
                "  #tb##Ttb#",
                "  #b# #tb#",
                "  ## #tb#",
                "     #b#",
                "     ##");
        layer(p, 3, 2 - 2 * bob, 0,
                "         #",
                "         ##",
                "    #   #o#",
                "    ##  #yo",
                "    #o##oyy",
                "   #oyooywy",
                "   #oyyywww",
                "  #oywwwyyw");
        layer(p, 1, 7 + bob, 0,
                "      #######",
                "    ##rrrooyy",
                "   #royywwyoo",
                "  #roywyoyyyr",
                "  #oyyyyrooor",
                " #royyyorbrrb",
                " #rooorb#####",
                " #rrrb##uu:::",
                "  #bb#ufu::::",
                "  #bb#:####::",
                "   ##:#owwy##",
                " # #::#oyyyro",
                " ## #::#orr##",
                " #N####:####b",
                " #nyN##b#y#::",
                "  #nNyn##N###",
                "   #nnNNy#",
                "    #####");
    }

    private static void hawkeye(Pixmap p, int stride, int bob) {
        layer(p, 0, 4 + 3 * stride, 0,
                "##",
                "#F##",
                "#FFF##",
                "#fFffF##",
                " #fuuffF##",
                " #FFfuuffF##",
                "  #FFf:uufF##",
                "   #fFFf:uff#",
                "  #FFfuu:uff#",
                "   #FFf::uff#",
                "    #fu:uf##",
                "   #Ff:u##",
                "    #####");
        layer(p, 3, 1 + bob, 0,
                "    ##",
                "    #y##   ###",
                "    #yNy###oyN",
                "     #NNyyoonn",
                "    ##nNNnn##r",
                "   #yynnnn#co#",
                "    #NnNn#swwc",
                "     #nNNn#cc#",
                "    #u#nnyn##N",
                "    #u##nNNyyn",
                "    #u#cc##Nnn",
                "    #f#iwwc###",
                "    #fu#aaac#y",
                "     #fu###:Ny",
                "     #Ffuu:#nN",
                "      #Ffuu#bn",
                "      #fFfu:#b",
                "       #ufFu::",
                "        #:ffu:",
                "        #::ffu",
                "        #nN#::",
                "       #yN#N##",
                "       ## ##");
        layer(p, 2, 15 + bob, 0,
                "##",
                "#N#",
                "#yN#         ##",
                " #yN##      #Ff",
                "  #yNN######ffu",
                "   #nyyNNnnN#fF",
                "    ##nnyyyN##n",
                "      #######Ny",
                "            #Ny",
                "           ##Ny",
                "          #uFff",
                "          #uFff",
                "           #ufF",
                "            #uf",
                "             ##");
    }

    private static void mender(Pixmap p, int stride, int bob) {
        layer(p, 5, 19 + stride, 0,
                "  #dglLLl",
                "  #dglLlg",
                " #dGlLGdg",
                " #gLGgddG",
                " #gGgdggG",
                " #gd##dgl",
                " ##  #glL",
                "    #glLg",
                "    #gGg#",
                "     #g#",
                "     ##");
        layer(p, 2, 1 + stride, 0,
                "         #",
                "        #l##",
                "        #lLl",
                "    ## #gLLl",
                "    #l##glGg",
                "    #lLGGggg",
                "     #lgddww",
                "    #lGgdgww",
                "   #lGgdwwww",
                "   #lGgdwwww",
                "  #LGggddgww",
                "  #lgd###dww",
                " #lgd#:::###",
                " #Ggd#::::::",
                "#lgG#::#iw#:",
                "#Gdg#::#LL#:",
                " ##gg#:####:",
                "  #gdg#:::::",
                " #wLLg######",
                " #LllLgGGg#N",
                "  #lGglll#yw",
                "   #gdgGGg#N",
                "    ##dggGg#",
                "      ##ddgg",
                "        ####");
        layer(p, 0, 18 + 2 * bob, 0,
                "   #",
                "  #L#",
                " #lwl#",
                "#LwwwL#",
                " #lwl#",
                "#n#L#n#",
                "#yN#ny#",
                " #yyy##",
                "  #nb#",
                "  #nb#",
                "  #nb#",
                "   ##");
    }

    private static void rimehorn(Pixmap p, int stride, int bob) {
        layer(p, 4, 22, 2 * stride,
                "     #Aaacaa#",
                "    #Aciaaa#",
                "   #acaaaA#",
                "   #aaaAA#",
                "   #aAA###",
                "  #caaA#",
                " #iciA#",
                " #icaA#",
                "#FF#FF#",
                "## ##");
        layer(p, 0, bob, 0,
                "                ##",
                "               #iw",
                "              #iwi",
                "              #icc",
                "       ##    #iicc",
                "       #w##  #icaa",
                "       #iii##iccAA",
                "        #iciicaAac",
                "        #icaaAacii",
                "       ##aaAaciicc",
                "      #ii##aaccaaA",
                " ##   #ciiaaaAAAff",
                "#i#  #aciiccAAffFF",
                "#w#  #acaaaAafFffu",
                "#i# #aaAAfuFFfu::u",
                "#ic###AafFffu::uFf",
                "#iwa##aafu:::uFfu:",
                "#iic##afu::ufFu::#",
                "#icca#au:###u::##w",
                " #icc##::#ror###wi",
                " #ciaa##:#ywyro#ic",
                "  #icaaa##oyyro#ca",
                "  #ciaaAA#######aA",
                "   #ccaaAAfFfu#A#:",
                "    ##aaAfuFu::#:u",
                "      ###:uf##::u:",
                "        #::#iw####",
                "         ###ci#",
                "           #a#",
                "            #");
    }

    private static void ram(Pixmap p, int stride, int bob) {
        layer(p, 5, 18, 2 * stride,
                "   #fu::#",
                "  #ffu::#",
                "  #Fu::#",
                "  #fu:#",
                " #Ffu:#",
                " #fu::#",
                "#f:::#",
                "#:##:#",
                "## ##");
        layer(p, 0, bob, 0,
                "             ###",
                "    #####  ##ffF",
                "  ##ywwyN##fFFff",
                " #ywwyNNny#FFfuu",
                " #wyNNnnyy#FfufF",
                "#wyNnnywyN#fuFFf",
                "#yNn##nNnn#uFffu",
                "#Nn# #ynb#ufFu:f",
                "#nn#  ##:fffu:Fw",
                "#nN#  ##uFu::uFf",
                "#ny# #n#:u::uFfu",
                "#bNyNNy##:::#ffu",
                " #nNynb##ro##:u:",
                " #bnn#f##owyro##",
                "  ###:fu##ryy#:f",
                "  #ffufFu:###:uF",
                "   #fu:fFu::uFfu",
                "   #u::#ffu:fu::",
                "    #u::#fu:#uff",
                "    ##:#:u:#f#::",
                "     ## #::#u##:",
                "         ##:##uu",
                "          #u:###",
                "           ##");
    }

    private static void moth(Pixmap p, int stride, int bob) {
        // Two pairs of beating wings with turquoise eyespots.
        layer(p, 0, 3 + stride * 3, 0,
                "###",
                "#xH###",
                "#xHHhh##",
                "#HhvsHhh##",
                "#HvppPHHHh##",
                "#hpcipvPHHhh#",
                "#vcwiavvPPph#",
                "#pacapvphPPv#",
                " #ppvvhHHhpv#",
                "  #vvHxHhPvv#",
                "   #vhhppv##",
                "    ######");
        layer(p, 3, 15 + stride, 0,
                "   ###vPPv#",
                "  #hHHhPpv#",
                " #HPppvvpv#",
                "#HhvsPPvv#",
                "#hPpvpv##",
                "#Pvppv#",
                " #phH#",
                " #hh#",
                " #P#",
                "  #");
        layer(p, 8, 1 + bob, 0,
                " ##",
                "#yy#",
                " ##u#",
                "   #:",
                "   #:##",
                "  #ywyy",
                "  #NyNN",
                " #vppvv",
                " #Pp###",
                " #pv#cc",
                " #v:#wi",
                " #vv#c#",
                "  #ppv:",
                "  #yNNy",
                "  #no##",
                "   #Pic",
                "   #pyw",
                "   #voN",
                "    #pP",
                "    #vp",
                "    #::",
                "     ##");
    }

    private static void bloom(Pixmap p, int stride) {
        layer(p, 0, 17, 0,
                " ##          #G",
                " #L###       #G",
                " #llGg###   #gG",
                " #GlGGlGg# #glG",
                "  #GGlGGGg##Gld",
                "  #gGGglGGdGgGG",
                "   #ggGGglggGdd",
                "    ###ggdggdGG",
                "   ##gGGglGgGgd",
                "  #glGlGgGdgGg#",
                " #gGglggGddgGg#",
                "#GggGgd#dgGg#dg",
                "###dd## #gg# #d",
                "   ##  #gG#   #",
                "       ###");
        layer(p, 1, 1 + stride, 0,
                "           ###",
                "         ##HxH",
                "    #### #xHHH",
                "   #xxHH#xHHhr",
                "   #xHHHhHHhrr",
                "   #HHhrhhrhvp",
                "    #HhrrhvpPP",
                " ###rhhrvPPppv",
                "#xxHhhvPpv##::",
                "#xHHhvPp#lL##:",
                " #Hhhrp##wwL##",
                "  #rrpv##lll##",
                "  #hhp#:v####:",
                " #xHHpv##w##w#",
                "#xHHhrp:#w##w#",
                "#hhrhHPpv###vv",
                " ##hhHHPpvvppP",
                "  #rhhHHppPHHh",
                "  #hH##HHPhHHr",
                "   ##  #HhhrhH",
                "       #hh#rhH",
                "        ## ##h",
                "             #");
    }

    private static void briarKing(Pixmap p, int stride, int bob) {
        layer(p, 4, 25, stride * 2,
                "  #glgddd#",
                " #GlGgdggd#",
                " #lGgddGgd#",
                " #GgdggGgd#",
                " #ddgGGgg#",
                " #tbdggd#",
                " #Tttbbtb#",
                " #ttbtTtb#",
                "#Ttbbttbb#",
                "#btbbtTtb#",
                "#TybbTyt#",
                "#ww##ww#",
                "##  ###");
        layer(p, 0, bob, 0,
                "         ##",
                "  #     #y#",
                "  ##   #yN#  #",
                "  #y#  #Nn# #y#",
                "  #Ny# #nt# #N#    ##",
                "   #Ny##Tt##NT#   #Ll",
                "   #TNyTNtTNy#   #LlG",
                "    #ttTTTTt#  ##lGGl",
                " #   ##ttTt# ##lGGGlG",
                " ##    #TTt# #lGgGlGg",
                " #y#   #TTt##LlggGLlG",
                " #Ny###tTtb#LlGGglGgg",
                "  #TNNttTt#lGGgdlGgGG",
                "   ##bttbtGlGgdglLGGl",
                "     ##dglGgdggGGGglG",
                "  ####dGllGggGggglGgd",
                " #LlGgglGGdgLLgggGdgG",
                " #lGGglGgdgglLLlGggdG",
                "  #ggGgddggggGGGlGgdg",
                "  ##gdgLlGg####ggGggd",
                " #lgggllGg#rrr###gGGg",
                "#LlGggGgd##oyyorr##gg",
                "##GgGgdd##oywwwyy#bgd",
                " #gGgdGlg#broyyy#btbt",
                " #dgGGlGgd#bbbb#btTtt",
                "#lgGglGggd#tTTtbt##bb",
                "#GgGlGGgdd#TwwT##:###",
                "#ggdgGgdgd#Nwwy##:###",
                "##dggdgGGg#Nwwy#yw#wy",
                " #gg#dggGgd#wy#bbTbbt",
                "#dg##ggdggd#y#gdtbtbb",
                "##   ##dggG#dglGgGgdg",
                "      #dgggdgllGGlGgd",
                "       #dg#ggGggGggd#",
                "        ## #dgddggd#",
                "            ###dgG#",
                "               ###");
    }

    private static void stormOwl(Pixmap p, int stride, int bob) {
        // The wing tips sweep further than the body.
        layer(p, 0, 6 + stride * 5, 0,
                "##",
                "#i##",
                "#ici##",
                "#ciici##",
                "#acciici###",
                "#Aaccccccaa##",
                " #AaaiiiiccaA##",
                "##AAaiiccccaAa#",
                "#iciiAaaaccAaci#",
                "#acciiiAAaAaaci#",
                " #aaaciiAaAacii#",
                "  #AAaccAaciic#",
                " ##cicAAaiiccA#",
                " #aciciAcaacA#",
                "  #aciiAAaaA#",
                "   #AacaAAAa#",
                "   #icAacAa#",
                "   #ciiaAa#",
                "    #acA##",
                "     #a#",
                "      #");
        layer(p, 9, 6 - stride * 2, 0,
                "##",
                "#i##",
                "#ciw##",
                "#aciwi##   ###",
                " #aciwwi###cii",
                " #Aaciwiicccca",
                " #aaAaciiiiicc",
                " #aciiAaaacciA",
                "#acii::AAAaciA",
                "#ciwF#rr##:Aaa",
                "#aii#owyyor##A",
                "#aci#yw#yyo##A",
                "#Aci#yy#yyo#Ny",
                " #aci#oyoo#A#N",
                " #AciF####Aa#n",
                "  #AaciiAAacA#",
                "  #acAacAAaccA",
                "  #AcicaAcciic",
                "   #Aaccaacicc",
                "   #AacAaciica",
                "   #AaacaiicaA",
                "   #AAaAacAacA",
                "    #AaAAaacAa",
                "    #AaaAcaAac",
                "   #NNNn#AAaci",
                "   #ynyN#AaAac",
                "   #y#y##AAaAa",
                "    # #  #Aaca",
                "          #Acc",
                "          #AAa",
                "          #Aa#",
                "           ##");
        layer(p, 3 + bob, 30 - stride * 2, 0, "   i", "  ic", " ici", "iiii", "  ic", " ic", " i");
    }

    private static void sunScorpion(Pixmap p, int stride, int bob) {
        // Segmented tail curves over the shell, ending in a red barb.
        stamp(p, 11 + stride, bob, 0, false,
                "      #########",
                "    ##yyNnywwyy##",
                "   #ywwNnyyyNNNny##",
                "  #yyNNnnNNnnbbnyyN#",
                " #yNNnb##bbb#  #nNyn#",
                "  #Nnb#      ##nnyNNn#",
                " ##bb#       #NnnyNnn#",
                "#oorr#       ##bbnnb#",
                "#yorr#        #yyNNn#",
                "#oryr#       #NyyNnn#",
                "#rr#o#       #nNNnnb#",
                "#r# #r#      ##nbbb#",
                "##   #       #yNNNn#",
                "            #wyNNnb#",
                "           #yyyNnb#",
                "          #NyNnnb#",
                "         #nnnnbb#",
                "         ######");
        layer(p, 5, 18, stride * 2,
                "       ######",
                "    ###yyNnnb#",
                "   #yyyNNnbbb#",
                "  #yNnbbb#nn#",
                "  #nn#######",
                "  ####yyyyNn#",
                "   #yyNNnnnb#",
                "  #NNnbbbb##",
                " #Nnb##  ##",
                " #nb# ###NNn#",
                " #b###yyNNnb#",
                " ## #Nnnnnb#",
                "    #nn###",
                "   #nn#",
                "   #n#",
                "   ##");
        layer(p, 13, 14 + bob, 0,
                "     ######",
                "   ##yyNnNy",
                "  #yyNnNywy",
                "  #NNbnNyyN",
                " #nnbbNnnnn",
                " #bnNyN####",
                "#NnyNnNyyww",
                "#nyNnbNyyyn",
                "#NnnbbnNNnn",
                "#nbb####bNN",
                " #bb#orr##n",
                "  #b#ywyo##",
                " #nnb#ror#b",
                " #nNnb###bn",
                "  #Nnb#yNnb",
                "  #nb# #yy#",
                "   ##  #ny#",
                "        ##");
        layer(p, 0, 23 + stride, 0,
                "       #######",
                "   ####yNNnnyN#",
                "  #yyNNnbbnNnb#",
                " #wyNNnnb##bb#",
                "#wyNNNnnn###",
                "#yNNNnNNNnNn#",
                "#NNnnnNyyyoor#",
                "#NnbbnNnboror#",
                "#nn# #nbb###rr#",
                "#bN#  ###   ##",
                " #oN#",
                " #roN#   #",
                "  #roo###r#",
                "   ##rrr##",
                "     ###");
    }

    private static void frostQueen(Pixmap p, int stride, int bob) {
        // Free-floating ice shards on either side of the cloak.
        layer(p, 2, 12 + stride * 3, 0,
                "  c",
                " ic",
                " iac",
                "iiac",
                "icaa",
                " caa",
                " ac",
                " a");
        layer(p, 0, 28 - stride * 2, 0, "  i", "iciic", "  i", "", "    c", "   cic", "    c");
        layer(p, 3, 2 - stride * 2, 0,
                "                   #",
                "             #    #i",
                "             ##   #i",
                "             #i# #ic",
                "         #   #ci##ca",
                "         ##  #ic#acP",
                "         #i##acaaiPs",
                "          #icciicPss",
                "          #cciaacPPp",
                "         #pacciiacpp",
                "        #Ppvaacciaca",
                "        #PpvvAAAccca",
                "       #Ppv:#A:::AAa",
                "       #ppv:#cc####A",
                "       #Ppv:#iwicc##",
                "       #Ppv:#ccic##:",
                "      #pPpv::######:",
                "      #pPPpv::A###A:",
                "     #pPpppvv:A:::Av",
                "    #pPPpvaiiAcAvAvp",
                "   #pPPpvaaciicAAAps",
                "   #PPpvaAAaciiicPss",
                "  #PppvaAcAAaccacPss",
                " #PppvAaaccAAaAcAcPP",
                " #pvvaaacAcaA:vvpAaP",
                "#pvvaciiAAaiA:vpppAa",
                "#vvaiciiAaciA::ppPvA",
                "#vaicia#AaiaA::vppvA",
                "###cii##aacaA:AvvpvA",
                " #iic# #AacA:AApaAac",
                "  #ca# #Aaa:AApicAca",
                "  #a#  #AaA:AAcaAAca",
                "   #  #AacA:AAaApvAc",
                "      #aacAAaaApppvA",
                "     #AaciAaciApPPpA",
                "     #aicAAccAapPsPA",
                "    #AacAAccAavpPPpA",
                "    #ciAAciAAvppPpvA",
                "   #icAaciAAvpppvAAa",
                "   #cA#ciAAappvAacac",
                "  #c# #cA#AapvAacAAc",
                "  ## #cA#AapvAacA#ca",
                "     ## #apvAacA##a#",
                "       #avA#ca##  #",
                "       ## #ca#",
                "          #a#",
                "          ##");
        layer(p, 5 + bob, 34 + stride, 0,
                "  c",
                " cic",
                "ciwic",
                " cic",
                "  c");
    }

    private static void warden(Pixmap p, int stride, int bob) {
        // Root feet and the ragged mantle.
        layer(p, 9, 45, 2 * stride,
                "   #bttTttbb##",
                "    #btTttbb#",
                "    #tTttbbt#",
                "    #Tttbbtt#",
                "   #tTtbbtTb#",
                "   #TttbtTtb#",
                "  #tTtbtTtbb#",
                "  #TttbtTbbt#",
                " #TtbbtTttbtb#",
                "#TttbtTttbbbt#",
                "#t##bTtt#btbb#",
                "## #Ttt###bb##",
                "  #ttb#   ##",
                "  ####");
        layer(p, 9, 25 + bob, 0,
                "     #ggggggggggggg",
                "    #gGgdggGggdgggg",
                "   #glGdgGgggGgddgd",
                "  #gGGdgGgdglGgdggg",
                "  #gGdgGgddgGgdggdd",
                " #gGdgggd#ggddggdbt",
                " #gdggdd##ddbbbtbtt",
                " #dggdd#tTtbbbttTt#",
                " #ggdd#tTtbbbtTtb#o",
                " #gdd#tTttbtbTtb#ow",
                "  #d#tTTtbbTbtt#oyw",
                "  ##bttbtbTttbb#oyw",
                "  ##btbbtbttb#tb#oy",
                "  #gdtbbTtbtb#Ttb#o",
                "  #Ggdbttbbtb#ttbb#",
                " #gGgd#bbbtbtb#ttbb",
                " #Ggdd##btTtbtb#ttb",
                "#gGdd#dbtTtbbTtbbb#",
                "#Ggd#ggtTtbtbttbtb#",
                "#gd#dggtbbtTbbtbtb#",
                "## #ggd#btTt#bTtbb#",
                "   #gd##ttb##btTb##",
                "   ## #ttb#  #tt# #",
                "      ####    ##");
        // Hanging boughs and talons.
        layer(p, 0, 26, 2 * stride,
                "    ##ggddggg##",
                "    #gGgdgggdg#",
                "   #glGdggdgGg#",
                "  #glGdggdglGg#",
                " #ggGgdddggGgd#",
                " #ggddbtbgggd#",
                "#ggd#btTtbgd#",
                "#gd#btTtbtb##",
                "## #tTttbTtb#",
                "  #tTttbtTtb#",
                "  #TttbtTTtb#",
                " #tTtbbtTtbb#",
                " #TttbtTttb##",
                "#tTttbTttbbt#",
                "#TtbbtttbbtTb#",
                "#tbbtTtbbbtTt#",
                "#tb#Tttb##ttT#",
                "#tb#ttb# #btT#",
                "#b##tb#   #bt#",
                "## #tb#   #bt#",
                "   #b#     ##",
                "   ##");
        // Branching antlers, amber crown and heartwood mask.
        layer(p, 0, bob, 0,
                "          #              ###",
                "         ##             #ywy",
                "        #t#     #       #yyw",
                "   #    #T#    ##      #royw",
                "   ##  #tT#   #t#  #   #boyy",
                "   #T# #Tt#  #tT#  ##  #bywo",
                "   #Tt#tTt###tT#   #y##booyy",
                "    #TttTtttTt#    #yyooyyyb",
                "    #ttTtbbtt#    ##oyy#oywr",
                "     #bTtb###   ##gg#oyy#oyr",
                " #    #tTt#    #glGg#byyy#or",
                " ##   #tTt#   #gGgdlG#oyyyoo",
                " #T#  #bTtb###glGgGlGg#booyy",
                " #tT##tbTttb#gggGgGGgd#bbbb#",
                "  #tTTtttTttgGgggGgd#btTttbb",
                "   ##bbtbtTtgdglGGd#tTttbttT",
                "     ###bgttdglGGd#tTtbbtbtt",
                "       #lgdbggGgd#tTbtbTttbb",
                "    ###lgGgdgggd#tTttbTttbTb",
                "  ##lgGgGggdggd#ttbtbTttbtTT",
                " #lLGGggdgllGgd#bbtbtbttbTtt",
                "#llGGggdgllGgd####btbbtttTtb",
                "##gggdggllGgd#:r####bbtTttbb",
                " #ggdggglGgd#::royor###bTtbb",
                "##gdggdgGgd##::oyywwyyr##tbt",
                "#Gdgggddgd#tt##roywwyy#bt#bT",
                "#gggddggd#tTtbt##roor#btt#tt",
                "#gd#dggd#tTtbttTb####btTb#Tb",
                "## #ggd#tTtbbtTttb#bttTtb#tb",
                "  #ggd##ttb#btbtbb#bTttb####",
                "  #gd# #tb# #tb#b# #ttb## ##",
                "  ##   ##   ## ##  #tb#",
                "                   ##");
    }

    private static void wallchy(Pixmap p, int stride, int bob) {
        layer(p, 9, 31, 2 * stride,
                " ##########",
                " #ufFFffuu#",
                " #fuu::uf:#",
                " #:::ufuu:#",
                " #Fffu:::u#",
                "  #::u::#:#",
                " ###ffff###",
                "#Ffffuffuf#",
                "#fu::::u::#",
                "###########");
        layer(p, 2, 1 + bob, 0,
                "  ######  ######   ####",
                "  #fFFF#  #fFff#   #Fff",
                "  #ffuf#  #ffuf#   #ffu",
                "  #ufuu####uufu#####ufu",
                "  #u:::fuu:::uu::fuu:::",
                "   ##ffffffffffffffuuff",
                "    #uu::uufu::uf::uuf:",
                "    #::u:uuf::uuu:uu:::",
                "    #ffffff:fffu:fff:ff",
                "    #ufufuu:ufuu:ufu:fu",
                "    #uuu:::uuuuuu::::::",
                "    #ff:ffffuuu:ffffffu",
                "    #fu:ufuuuuuu::fu:ff",
                "    #uu####uu::uu:::u::",
                "    #u:#ror#####:::u:uu",
                "    #::#owyooorr####:#:",
                "    #u:#rywwwyyyorr##::",
                "    #fu##orywyyor##:::u",
                "    #u:u#########::u:uf",
                "    #::u::fff:fffuuu::f",
                "    #fu:urrr::::::rrr::",
                "    #u::#oyyyyyyyyyyyyo",
                "    #:u#wy#############",
                "    #uu#y#Ff#:##Ff#u#Ff",
                "   ##fu#o#uu#:##u:#:#u:",
                "   #fuu#r###::::##::::#",
                "   #u::#r:#:##::#:##:::",
                "   #fu:##ruu#:f#F#ufF#f",
                "   #uf:u#rroooorrrooooo",
                "    #uu::#######uu:####",
                "    #fuu:fffu::ufu::uff",
                "    #uu:ufuu::uuu:uuu::",
                "    #::#######::#######",
                "     ###     ####");
        layer(p, 0, 19 + bob, 3 * stride,
                "    ######",
                "   #fFFffu#",
                "   #ffufu:#",
                "   #uufuu:#",
                "    #u:u:#",
                " ##########",
                "#Fffffffu:u#",
                "#ffuuuuu:fu#",
                "#uu:uu::uf:#",
                "#u::###:uu:#",
                "#ffu#yN#:u:#",
                "#uu:#no#::u#",
                "#::u###fff:#",
                "#fffu::ufuu#",
                " #uu:uuuuu#",
                "  ########");
    }

    private static void swampy(Pixmap p, int stride, int bob) {
        layer(p, 0, 19 + bob, stride,
                "    #####     ###",
                "  ##lgGgl#####Gll#",
                " #LlGGGgGGlggGGgg#",
                "#lGGGlGgGGGggGgg#",
                "#GGgggGgggGGgggd#",
                "#Gggddgggggggdd#",
                "#gggd##dddggdd#",
                " #dg#  #######",
                " #ggGg#####",
                " #gGGGggggg#",
                "  #########");
        layer(p, 4, 3 + stride, 0,
                "      ##",
                "  ### #G#         ##",
                "  #ll###G#       #Ll",
                "  #lGg#gg###    #lGG",
                "   #glgGGgg#####gggG",
                "    #dgGllGGggGlllgG",
                "    ####ggGGGGGllGGG",
                "   #LllL##glGggGGllG",
                "  #lgGGgGl#GGGlggGGG",
                " #lG######g#gggGgggg",
                " #G#oywwyo#gGGGllGll",
                " #g#oy##yo#gGllGGGGG",
                " #d#oywwyo#gGGGgg#GG",
                " #dd#oyyo#dGGgggg#gg",
                "  #gG####gggggdggggg",
                "  #GllGGGggGgggggggg",
                " #GllGGlGGgggdddgddd",
                " #GGGGggggddd#######",
                " #gGGd#####::ww#:ww#",
                " #ggd#:ww:::::::::::",
                " #ggd#:::::hhh:::hhh",
                " #ggd#:::hhHHHHhhHHH",
                "  #gd#::hhHxxHHHHHxx",
                "  #dg#whhHHHHhHHHHHh",
                "   #dg##hhhhhhhhhhhh",
                "    #ggG############",
                "     #dGGGllGGllGllG",
                "      #ggGGGGggggGgg",
                "       #dddggGGggggg",
                "        ###ddddddddd",
                "           #########");
        layer(p, 4, 26, 2 * stride,
                "  #GlggGG#",
                "  #gGGggd#",
                "  #Gggdg#",
                "  #gGgd#",
                "  #gggd#",
                " ##gGgg##",
                "#LGGGGlGg#",
                "#Gg#Gg#Gg#",
                "## #gg# ##",
                "    ##");
        layer(p, 0, 9 - stride * 3, 0,
                "  ll",
                " lLLG",
                " lLGG",
                "  GG",
                "",
                " l");
    }

    private static void morlo(Pixmap p, int stride, int bob) {
        layer(p, 0, 3 + stride * 3, 0,
                "          ## ",
                "         #H#",
                "       ##xh#",
                "     ##xHhh##",
                "    #xHHhhhr###",
                "   #xHHhvvhHhhh##",
                "  #xHhrv#vhhHHhhh###",
                " #HHhrv# #vhhrHHHhhh#",
                " #Hhrv# #HvhhhrhHHh#",
                "#Hhrv#  #hhvhhhrhh#",
                "#hrv#  #Hhhvhhhhrh#",
                "#rv#   #hhhvhhrrhh#",
                "#v#   #hhhvhrvrrr#",
                "##    #hhvhrvvrr#",
                "#    #hhvhrvv##v#",
                "    #hhvhrv## #v#",
                "   #hhvhrv#    ##",
                "   #hvhrv#      #",
                "   #vhrv#",
                "   #hrvv#",
                "   #rv#v#",
                "   #v# ##",
                "   #v#  #",
                "    #");
        layer(p, 8, 3 - stride * 2, 0,
                "   #",
                "   ##          #",
                "   #p#         #x",
                "   #Pp#        #H",
                "   #sPp##     #xH",
                "    #sPpp##   #Hh",
                "    #pPsPpp###hhr",
                "    #pspPsPpv#h#v",
                "    #pPpvpPpvv#vv",
                "    #vpPpvpPvvpvp",
                "     #vpPpvpPpvpP",
                "      #ppPpvvpppp",
                "     #vppvvvppppv",
                "    #Ppv####vvvpv",
                "    #pv#Hhr##vvv#",
                "    #pv#xHhrr###v",
                "    #vv#xwwHHhr##",
                "     #v#HxxxHh#vv",
                "     #vp###hh#vv#",
                "      #vvv###::#:",
                "      #pv#F######",
                "       #v#ww:hHxx",
                "       #v#ww:hhHH",
                "        ##w#:rhHH",
                "        ##w#:::::",
                "        ##w##::::",
                "         #F#v####",
                "         #:#ppvvp",
                "          ##vPpvP",
                "         #vppvvvP",
                "         #ppvHHhv",
                "        #pvvHxxHh",
                "        #vvvHwwHh",
                "        #vvvhHHhv",
                "         #v#vvvvp",
                "         ## #vvpp",
                "         #   #vpp",
                "              #vp",
                "               #v");
        layer(p, 0, 30 + bob, 0,
                "  H",
                " HxH",
                "  H",
                "     h",
                "    hHH",
                "     h");
    }

    private static void torro(Pixmap p, int stride, int bob) {
        layer(p, 9, 33, stride * 2,
                "     ##tbbtt#",
                "     #Tttttb#",
                "    #NnnyyyN#",
                "    #yyyNNnb#",
                "    #tbbbtbb#",
                "    #tttttb#",
                "    #ttbtbb#",
                "   #NNNnnn#",
                "  #yNNnnnb#",
                " #NTtttttb#",
                " #:uu:::::#",
                " ##########");
        layer(p, 3, 4 + bob, 0,
                " #",
                " ##         ###",
                " #F#       #rro##",
                " #wF#     #rrroyo#",
                " #FwF#    #ro##yro#",
                " #uFwF#  #orr# #yr#   #",
                " #uFwwF##orrr###yo#####",
                " #ufFwwF#orr#ryyyooorry",
                "  #ufFFwwF##rroyyroorrN",
                "  #uuffFwwwF#royyroroyy",
                "   ##uufffFF#royyrryyww",
                "     ##uuuuu#onNnyyyNnn",
                "    ###bu:##nyNNNnyNNny",
                "   #TTtt##bnnyyyyyyyNnn",
                "  #tttbbbb#nN##nnnnn###",
                "  #bb###bb#yn#######Nyy",
                "   ##   ##byn#owyyor#ny",
                "         #bnn#rrywyyor#",
                "         #btn##bbb###bb",
                "         #bttTttttbbbtt",
                "         #btttbbT######",
                "          #bbtt#TTTTTTT",
                "         ##bbt#TTtttttt",
                "        #ttbbb#ttb###bt",
                "       #yNnbbb#ttb###bt",
                "      #wNnnnbbb#ttttttb",
                "      #yNnnnbtb#bbb#yy#",
                "       #Nnnbttt####wyNn",
                "        #nbttbtbtb#yNnn",
                "        #btbtttbbb#yyNn",
                "        #tttttbbtb#NyNN",
                "         #tbtttbbb##NNN",
                "        #NNnnNNNNnn####",
                "        #yyyyNNNNNnyNNN",
                "         #nNNnnnnbnnnNN",
                "          #######bb####",
                "                 ##");
        layer(p, 0, 21, stride * 2,
                "      ####",
                "    ##Ffff##",
                "   #Fwwfffu:#",
                "  #wFFFFfuu:#",
                " #fFff#fffuu#",
                " #ffu#y#fu::#",
                " #uff#o#uu:#",
                "  #uu:#u::#",
                "   #b##::##",
                "  #Ttttbbb#",
                " #tTTtttbb#",
                " #btttbttb#",
                " #btbtbtbb#",
                "  #b#b#bb#",
                "   #:#::#",
                "    ####");
    }

    private static void turret(Pixmap p, int bob) {
        layer(p, 0, 1, 0,
                " ##   ##",
                " #f###f#  ####",
                " #FfffF#  #yNN",
                " #ufffu####ywN",
                " #uu::ufff#yyN",
                " #u::u::#:u#Nn",
                " #uufFfuuu:#:#",
                "  ###########:",
                "  #fFFFffu::uu",
                "   #uuuu::::::",
                "   #fuuuuf:uuf",
                "   #uu::uf:uuu",
                "   #::uuffuffF",
                "   #uf:fuu:#Nn",
                "   #uu:uu::#oy",
                "   #u::::::#oo",
                "   #ff:ffff#rr",
                "   #uf:uuu:###",
                "   #uu:::::::u",
                "   #u::fffff:f",
                "   #ff:uuuuu:u",
                "   #uu:u::u::u",
                "  #fFFffFfffff",
                "  #uuuuuuu:uuu",
                " #fffu:fff:fff",
                " #ufuu:ufu:uuf",
                " #uuu::u:::u::",
                "#fffffffffffff",
                "#uuuuuuuuuuuuu",
                "##############");
        layer(p, 1, 10 + bob, 0,
                "    ##",
                "   #y#     #",
                "  #yn######yN",
                " #Nnbbbbbb#yo",
                "#r###########");
    }

    private static void bellmaw(Pixmap p, int stride, int bob) {
        layer(p, 7, 26 - stride * 2, 0,
                " #####",
                "#yNNnn#",
                "#yNnyN#",
                " #NnyN###",
                "  #NNnnyN#",
                "   ###Nnb#",
                "      #nN#",
                "       #nN#####",
                "        #nb#yNN###",
                "         ##NNnNnnn",
                "          ##Nn##yo",
                "            ## #yy",
                "              #yww",
                "             #ywww",
                "             #yNNn",
                "              #Nnn",
                "               ###");
        layer(p, 11, 1 + bob, 0,
                "           ###",
                "          #yww",
                "         #ywww",
                "         #ynn#",
                "         #Nnn#",
                "          #yNN",
                "          ##NN",
                "        ##yyyy",
                "      ##yywwyy",
                "     #Nywwwyyy",
                "    #NnwwyyyyN",
                "   #NnwyyNNNny",
                "   #ynyNNNNnyy",
                "  #NynyNNnnyww",
                "  #yNnyNNnnNyy",
                "  #yNnNNnnnnNN",
                "  #yNnNnnyNNnN",
                "  #Nn####nyNNn",
                "  #yn#woo###nn",
                "  #yn#ywwyor##",
                "  #yn#owwwyrob",
                "  #yn#rryyr#bn",
                "  #ynN####bnnN",
                "  #ynNnnnnnnyw",
                " #yyNNnnNNnNNy",
                " #NyyNNNyyNNnN",
                " #nyyyyyNNNnNN",
                "#wyNNNNNnnnNNN",
                "#yN#b#########",
                "#N#bbb#rrrowww",
                " #bbrrr#oooooy",
                " #br##rr###rrr",
                "  ##  ########");
        layer(p, 1, 12 + stride * 2, 0,
                "       y",
                "      yN",
                "   y yN",
                "  yN N",
                " yN n",
                " y n",
                "yN n",
                "y  n",
                "N  n",
                "N  n",
                "y  n",
                "yN n",
                " y n",
                " yN n",
                "  yN N",
                "   y yN",
                "      yN",
                "       y");
    }

    private static void hexfox(Pixmap p, int stride, int bob) {
        layer(p, 0, 9 + stride * 2, 0,
                "   #",
                "  #w#",
                "  #ww#",
                " #wwww#",
                " #wiww#",
                "#wiwii#",
                "#icwiw#",
                "#iaiii#",
                "#apcic#       #",
                "#pppac#      #i#",
                "#Pspv#      #wi#",
                "#PsPp#     #wiic#",
                " #HPp#     #aica#",
                " #hHp#    #paacp#",
                " #hHP#   #pPPpp#",
                "  #hHP###ppPPp#",
                "  #hHPHPppPph#",
                "   #hHPPxxHh#",
                "   #hhHHxxHh#",
                "    #hhHHHHh#",
                "     ##hhhh#",
                "      #####");
        layer(p, 12, 24, 2 * stride,
                "##hHHxHHrr###",
                " #hHrHHhrhHrh",
                "  #hhHHHhrrhH",
                "   #hhHhrrhHx",
                "    #hHHhHxww",
                "    #hHHhHxww",
                "    #hHHhhHHx",
                "    #hHHrhhHH",
                "    #hHr#hhhr",
                "   #hHr# #hhr",
                "   #Hrr# #hhr",
                "  #wwH#  #Hrr",
                "  #ww#   #wwH",
                "  ##     #www",
                "         ####");
        layer(p, 11, 1 + bob, 0,
                "##",
                "#H#",
                "#Hx##",
                " #xHh##",
                " #HwxHh##",
                " #HwwxHh#  ###",
                " #HwxwxHh##xHH",
                " #HxHhxxHHxHHH",
                "  #HHhhHHxxHHh",
                "  #hhhrHxxHHhr",
                "   #hr#xHHHhrx",
                "   #r#xHHHhrxx",
                "  #x#xHHhrhxww",
                "  #Hh####rrhwH",
                " #xHHh#ci###hH",
                "  #wxxh#wiia##",
                "  #wwwxh#ia#Hr",
                " #wwwwxx####hr",
                "  #iiwwwxxxxHH",
                "  #iicwwwxxxww",
                "   #cciwwwww##",
                "    ##ciwwww:#",
                "      #ciwwwww",
                "       #ciwwww",
                "        ##ciiw",
                "          ####");
    }

    private static void astralis(Pixmap p, int stride, int bob) {
        layer(p, 15, 3 + stride * 2, 0,
                "       ###",
                "       #wi",
                "       #wi",
                "      #wiw",
                "      #wii",
                "    ##iaci",
                "   #ciiaaa",
                "   #iia#Aw",
                "    #aaA#i",
                "     #AAAa",
                "    #iacAa",
                "   #iiaAAi",
                "   #icaAaA",
                "   #acAAaA",
                "    #aA#ca",
                "     #A#aa",
                "      ##AA",
                "        #a",
                "      ###A",
                "     #ciiA",
                "     #aaiA",
                "      #aaa",
                "       #aA",
                "       #AA",
                "       #aA",
                "      #iaA",
                "     #icAA",
                "    #iiAaA",
                "   #iiAAca",
                "  #icAAcca",
                "  #icA#cca",
                " #icA#ccaA",
                " #caA#iaAA",
                " #ca#ciAAi",
                "#aa#ciAAic",
                "#A#ciAAicA",
                "##ciAAicAA",
                " #icAicAAi",
                "#icAicAAia",
                "#caicA#aAA",
                "#Aia##aAA#",
                "#a##aaAA#",
                "## #aaA#",
                "   #aA#",
                "   #A#",
                "    #");
        layer(p, 12, 9 + bob, 0,
                "           ##",
                "          #yw",
                "       ###Nyy",
                "      #NNnyny",
                "     #ynnyNaA",
                "    #yN#nNaaA",
                "   #yn#A#icAA",
                "  #yn#AcaaAcA",
                "  #ynAicaiaci",
                " #yyAciaicAcc",
                " #yNAiaaiAAAA",
                "#NnNaaAA#####",
                "#yNy#AA#:::PP",
                " #nyy#A#:ppPs",
                "  #nNn##:pPsw",
                "  #NyNnN##pss",
                "   #nNyNnNy##",
                "    ##nNyNnNy",
                "      ##nNyNn",
                "        ##nNy",
                "          ##n",
                "           ##");
        layer(p, 0, 4 - stride * 3, 0,
                "    s",
                "   PsP",
                "  Pswss",
                "   PsP",
                "    P",
                "",
                "    a",
                "   AaA",
                "    A");
        layer(p, 1, 23 + stride * 2, 0,
                "  ##",
                " #yN#",
                " #NyN#",
                "#yyNN#",
                " #nNn#",
                "  #n#",
                "   #",
                "",
                "     w",
                "    ywy",
                "     y");
    }

    private static void eclipse(Pixmap p, int stride, int bob) {
        layer(p, 0, 5 + stride * 3, 0,
                "           #   ##",
                "          #y# #y#",
                "       #  #N##yN#",
                "       #y##nyyn##    #",
                "     # #NynyNNNn##  #y#",
                "    #y##nnnyyNNNn###yN#",
                "    #NnyNNnnnnNNnyyyyN#",
                "    #nyyyNNNnnyNNNNNn#",
                "   #yynNNnnnNNnnnnnn#",
                "  #NyNNnn#######nnn#",
                " #NyNnn##       ###",
                "#yynnn#",
                "#yNnn#",
                "#Nnn#",
                "#nn#",
                "#nn#",
                "#nn#",
                "#Nn#",
                "#yNn#",
                " #yNn#",
                "  #yNn##        ###",
                "  #yyNNn########nnn#",
                "   #NyyNnnnnnNNNynnn#",
                "   ##nNNNNnyyNNNnyNNN#",
                "   #yyNNNnnyNNNNnnyyyN#",
                "   #NnnyyyynnNNNN####y#",
                "   #nn##nnNnnyNN#    #y#",
                "   #n#  #yyNNnnN#     ##",
                "   ##   #Nn##nnn#",
                "        #n#  #nn#",
                "         #    #n#",
                "               ##");
        layer(p, 10, 27 + stride * 2, 0,
                "   ###      ##   ###",
                "  #sPp##   #pp###ppv",
                "  #PppsP###:pppvvvvp",
                "   #pPPpp:pppvvvpppv",
                "   ##ppp::pvvvpppppP",
                "   #pv::vvvp#pppPsPP",
                "  #pv::#ppp#ppPssPPp",
                " #Pv::#p###pPssPppvv",
                " #p::#P# #PssPppvvvp",
                " #::#Pp# #sPpppvvvpp",
                " ## #pv##sPppvvvpppP",
                "    #v##PppvvvvpppPP",
                "   #v##Pppvvv#ppPPss",
                "   ## #ppvv##ppPssPP",
                "      #pv##ppPssPppp",
                "     #pv##pPssPppvvp",
                "     #v##pPssPppvvvp",
                "     ## #PsPppvvvppP",
                "       #PPppvvvppPPs",
                "       #ppvvv#ppPPsP",
                "       #pvv##ppPPPvp",
                "      #pv##ppPPpvvpp",
                "      #v##PPppvvvppP",
                "      ## #ppvvv#ppPP",
                "         #pvv##pPppp",
                "         #v##pPppp#",
                "         ## #ppp##",
                "            #pv#",
                "            #v#",
                "            ##");
        layer(p, 14, 2 + bob, 0,
                "   #",
                "   ##        #",
                "   #y#      #y#",
                "   #w#      #w#",
                "   #wN#    #Nw#",
                "   #wy#    #yy#",
                "   #ww#    #wy#",
                "   #ywy#  #ywy#",
                "   #ywy####wyN##",
                "   #NyyNyyNNNnnN",
                "  #yNNnnnnyyNNNN",
                "  #nNNnnn#rrroyw",
                " #ynyNNn##roywww",
                " #ynnn##:#rywwwy",
                " #nNN#v::##oyyyw",
                " #nN#vvppv######",
                " #yn#pvvvpPppppv",
                " #yN#pv####PPppp",
                " #yn#p#xxHH##ppp",
                " #yn#v#xwwxHH##p",
                " #nN#v#HxxxwwxHh",
                " #nN#p#hhHHxxxHH",
                " #yn#pp###hhHHHH",
                " #NyN#pvvv###hhh",
                "  #yn#ppvvvvv###",
                "  #nyN#ppv######",
                "   #Nyn#p#yyNNNN",
                "   #nyy#p#yNnnnn",
                "    #nNy########",
                "     #NNyyNNNyNN",
                "      ##nNNyyNNy",
                "        ##nnNyNN",
                "          ######");
        layer(p, 0, 38 - stride * 3, 0,
                "     ##",
                "   ##ss##",
                "  #PswwsP#",
                " #PswwwwsP#",
                "#PswwwwwwsP#",
                " #PPswwsPP#",
                "  #ppsspp#",
                "   ##pp##",
                "     ##",
                "",
                "     P",
                "     p");
    }


    private static void coin(Pixmap p, int frame) {
        if (frame == 2) {
            layer(p, 5, 0, 0, " #", "#y", "#w", "#w", "#y", "#y", "#y", "#y", "#o", "#y", "#y", "#o", "#o", " #");
        } else if (frame == 0) {
            layer(p, 0, 0, 0, "    ###", "  ##www", " #wyyyo", " #wyoot", "#wyotyy", "#wytyow", "#wytyow",
                    "#yytyoy", "#oootyy", "#oyyott", " #oyyyo", " #rooyy", "  ##roo", "    ###");
        } else {
            layer(p, 2, 0, 0, "   ##", "  #wy", " #wyo", " #yot", "#wyty", "#yyty", "#yyty",
                    "#oyty", "#oyty", "#oyot", " #oyo", " #roy", "  #ro", "   ##");
            p.setColor(0xfffcd3ff);
            p.drawLine(frame == 1 ? 3 : 10, 3, frame == 1 ? 3 : 10, 6);
        }
    }

    private static void potion(Pixmap p, boolean health, int frame) {
        layer(p, 0, 0, 0, "    ###", "    #Tt", "   ####", "   #wic", "   #:ca", "   #ic:",
                "  #ii::", " #wi:::", " #w::::", "#iw::::", "#iw::::", "#ic::::", "#c:::::",
                "#a:::::", " #a::::", " #aa:::", "  ##aaa", "    ###");
        p.setColor(health ? 0xc81c48ff : 0x234eddff);
        p.fillRectangle(2, 9, 10, 5);
        p.fillRectangle(3, 14, 8, 1);
        p.setColor(health ? 0xff4a57ff : 0x2995ffff);
        p.fillRectangle(3, 9, 7, 4);
        p.fillRectangle(4, 13, 5, 1);
        p.setColor(health ? 0xffb697ff : 0x9bfaffff);
        p.drawLine(3, 9, 10, 9);
        p.drawPixel(8, 13 - frame);
        p.setColor(0xfffef3ff);
        p.drawLine(2, 9, 2, 11);
        p.drawPixel(3, 8);
    }

    private static void orb(Pixmap p, boolean bolt, int bob) {
        p.setColor(bolt ? 0x10e4ff37 : 0xff451337);
        p.fillCircle(9, 9, 8 - bob);
        p.setColor(bolt ? 0x2662eaff : 0xb22040ff);
        p.fillCircle(9, 9, 5);
        p.setColor(bolt ? 0x28efffff : 0xff7c1fff);
        p.fillCircle(9, 9, 4);
        p.drawLine(9, 2 + bob, 9, 16 - bob);
        p.drawLine(2 + bob, 9, 16 - bob, 9);
        p.setColor(bolt ? 0xe9ffffff : 0xfff695ff);
        p.fillCircle(9, 9, 2 + bob);
    }
}
