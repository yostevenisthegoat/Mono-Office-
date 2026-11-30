package com.example.monooffice.core.proof

data class SpellingIssue(
    val word: String,
    val startIndex: Int,
    val suggestions: List<String>
)

data class GrammarIssue(
    val message: String,
    val excerpt: String,
    val replacement: String? = null
)

data class ProofingReport(
    val spellingIssues: List<SpellingIssue>,
    val grammarIssues: List<GrammarIssue>,
    val wordCount: Int
)

object MonoProofingEngine {

    private val dictionaryWords: Set<String> by lazy {
        val raw = """
            a able about above accept access account across act action active actual add address adjust
            admin advance after again against age agency agenda agent agree ahead aid aim air all allow
            almost alone along already also alter always am among amount an analysis analyze and angle
            animal annual another answer any anyone anything appear apply approach approve april arch
            archive area argue arm around arrange array arrive art article artist as ask aspect assess
            asset assign assist assume at attach attack attempt attend attention audit august author
            auto automatic available average avoid award aware away back background balance band bank
            bar base basic basis be bear beat because become been before begin behalf behind being
            belief believe below benefit beside best better between beyond big bill billion bind bit
            black blade blank block blog blood blue board boat body bold bond book border born both
            bottom box boy branch brand break brief bright bring broad brother brown budget build
            bullet business busy but buy by calculate calendar call calm came camera camp campaign can
            cancel candidate cap capital caption card care career careful carry case cash cast cat
            catalog category cause cell center central century certain chain chair challenge chamber
            chance change channel chapter character charge chart check checklist chief child choice
            choose church circle cite citizen city claim class classic clean clear clerk click client
            climate climb clock close cloud club coach code coffee cold collect college color column
            combine come comfort command comment commercial commit committee common communicate
            company compare compete compile complete complex component compose computer concept
            concern conclude condition conduct conference confirm conflict connect consider consist
            constant construct consult consume contact contain content context continue contract
            contrast control convert cook cool copy core corner corporate correct cost could council
            count counter country couple course court cover create creative credit crew crisis criteria
            critic critical crop cross crowd crown crucial culture cup current curve custom customer
            cut cycle daily damage dance danger dark data database date daughter day dead deal dealer
            dear death debate debt decade decide decision declare decline decrease deep default defeat
            defend defense define definite degree delay delete deliver demand demonstrate density deny
            depart department depend deposit depth derive describe description design desire desk
            detail detect determine develop device diagram dialog diary dictionary differ difference
            different difficult digest digital dimension dinner direct direction director directory
            disable disagree disappear discipline disclose discount discover discuss discussion disease
            disk dismiss display distance distinct distribute district divide division do document
            does dollar domain domestic done door double doubt down draft drag drama draw drawer
            dream dress drink drive drop dry due during dust duty each eager ear early earn earth ease
            east easy eat echo economic economy edge edit edition editor educate education effect
            effective efficient effort eight either elbow elder elect electric element eliminate else
            email embed emerge emergency emotion emphasis employ employee employer empty enable enclose
            encounter encourage end endorse enemy energy enforce engage engine engineer enhance enjoy
            enough ensure enter enterprise entire entity entry envelope environment equal equip
            equipment equivalent era erase error escape especially essay essential establish estate
            estimate evaluate even evening event eventually ever every everybody everyone everything
            evidence exact examine example exceed excellent except exchange excite exclude execute
            executive exercise exhibit exist exit expand expect expense experience experiment expert
            explain explicit explore export expose express extend extent external extra extract
            extreme eye fabric face facility fact factor fail failure fair faith fall false familiar
            family famous fan fancy far farm fashion fast fat father fault favor favorite fear feature
            february federal fee feed feel fellow female fence festival fetch few fiber fiction field
            fifteen fifth fifty fight figure file fill film filter final finance financial find fine
            finger finish fire firm first fiscal fish fit five fix flag flame flash flat flavor flee
            fleet flesh flexible flight flip float flood floor flow flower fluid flush fly focus fold
            folder follow font food foot football for force forecast foreign forest forever forget form
            formal format former formula forth fortune forward found foundation four fourth frame
            framework free freedom freeze french frequent fresh friday friend friendly from front
            fruit frustrate fuel full fun function fund fundamental funding funny furnish further
            future gain galaxy gallery game gap garage garden garlic gas gate gather gauge gaze gear
            gender general generate generation generous genius gentle genuine get ghost giant gift
            girl give glad glance glass global globe gloom glory glove go goal god gold golden golf
            good goodbye goods google govern government grab grace grade gradual grain grand grant
            graph grasp grass grateful grave gray great green greet grid grill grin grind grip grocery
            ground group grow growth guarantee guard guess guest guide guideline guilt guitar gun guy
            habit hair half hall hammer hand handle hang happen happy harbor hard hardly harm harmony
            harvest hat hate have he head header headline health healthy hear heart heat heaven heavy
            heel height hello help helpful hence her herb here heritage hero hesitate hidden hide high
            highlight highly highway hill him himself hint hip hire his history hit hobby hold holder
            hole holiday hollow home honest honey honor hook hope horizon horror horse hospital host
            hot hotel hour house household housing how however huge human humor hundred hung hungry
            hunt hurry hurt husband hybrid ice icon idea ideal identify identity idle if ignore ill
            illegal illness illustrate image imagine immediate impact implement imply import impose
            impossible impress improve impulse in incentive incident include income increase indeed
            independent index indicate individual indoor industry infant infect inflation influence
            inform information ingredient initial initiate inject injure injury ink inline inner
            innocent input inquiry insect insert inside insight insist inspect inspire install instance
            instant instead instinct instruct instrument insure intact integrate integrity intend
            intense intent interact interest interface interior internal international interpret
            interval intervene interview into introduce invade invent invest investigate invite
            involve iron island isolate issue it item its itself jacket jam january jar jaw jazz jean
            jet jewel job join joint joke journal journey joy judge judgment juice july jump june
            junior jury just justice justify keep key keyboard kick kid kill kind king kingdom kiss
            kitchen knee knife knock know knowledge known label labor laboratory lack ladder lady
            lake lamp land landscape lane language lap laptop large largely laser last late later
            latest latter laugh launch laundry law lawn lawsuit lawyer lay layer layout lazy lead
            leader leadership leading leaf league lean learn least leather leave lecture left leg
            legacy legal legend legislate leisure lemon lend length less lesson let letter level
            liberal liberty library license lid lie life lift light like likely limit line linear
            link lion lip liquid list listen literal literary literature little live load loan local
            locate location lock lodge log logic logo lone long look loop loose lose loss lost lot
            loud lounge love lovely low lower loyal luck lucky lunch lung luxury machine mad magazine
            magic magnet magnitude mail main mainly maintain maintenance major majority make maker
            male mall manage management manager manner manual manufacturer many map march margin
            marine mark market marketing marriage marry mask mass massive master match mate material
            math matrix matter mature maximum may maybe mayor me meal mean meaning meanwhile measure
            meat mechanic mechanism media medical medicine medium meet meeting melt member membership
            memory men mental mention menu merchant mercy mere merely merge merit mess message metal
            meter method metric middle might mild mile military milk mill million mind mine mineral
            minimal minimum minister minor minority minus minute miracle mirror miss missile mission
            mistake mix mixture mobile mode model moderate modern modest modify module moist mold
            molecule moment monday money monitor monkey month mood moon moral more morning mortgage
            most mostly mother motion motivate motive motor mount mountain mouse mouth move movement
            movie much mud multiple multiply murder muscle museum music musical must mutual my myself
            mystery myth nail naive name narrow nation national native natural nature navigate near
            nearly neat necessary neck need negative neglect negotiate neighbor neither nerve nest net
            network neutral never nevertheless new newly news newsletter newspaper next nice night
            nine nobody nod noise nominal none nonetheless noon nor normal normally north northern
            nose not notable note notebook nothing notice notion noun novel november now nowhere
            nuclear number numerous nurse nut oak obey object objective obligation observe obtain
            obvious occasion occasionally occupy occur ocean october odd odds of off offend offense
            offer office officer official often oil okay old olive olympic on once one ongoing onion
            online only onto open operate operation operator opinion opponent opportunity oppose
            opposite option or oral orange orbit order ordinary organ organic organization organize
            orient origin original other otherwise ought our ourselves out outcome outdoor outer
            outfit outlet outline output outside outstanding oven over overall overcome overflow
            overhead overlap overlook overnight overseas owe own owner ownership oxygen pace pack
            package pad page pain painful paint painter painting pair palace pale palm pan panel
            panic pant paper parade paragraph parallel parent park part partial participate particle
            particular partly partner partnership party pass passage passenger passion passive past
            pasta paste pat patch patent path patience patient pattern pause pay payment peace peak
            pear peasant peer pen penalty pencil people pepper per perceive percent percentage
            perception perfect perfectly perform performance perhaps period permanent permission
            permit person personal personality personally perspective persuade pet phase phenomenon
            philosophy phone photo photograph phrase physical piano pick picture pie piece pig pile
            pill pilot pin pine pink pioneer pipe pit pitch pixel pizza place plain plan plane planet
            planner plant plastic plate platform play player please pleasure plenty plot plug plus
            pocket poem poet poetry point pointer poison pole police policy polish polite political
            politician politics poll pollute pollution pond pool poor pop popular population porch
            port portion portrait pose position positive possess possession possible possibly post
            pot potato potential pound pour powder power powerful practical practice praise pray
            prayer preach precede precise predict prefer preference pregnant premise premium prepare
            prescribe presence present presentation preserve president press pressure pretend pretty
            prevent previous previously price pride priest primary prime primitive prince princess
            principal principle print printer prior priority prison privacy private prize pro
            probable probably problem procedure proceed process produce producer product production
            profession professional professor profile profit program progress project prominent
            promise promote prompt proof proper properly property proportion proposal propose
            prospect protect protection protein protest proud prove provide province provision
            public publication publish publisher pull pulse pump punch punish pupil purchase pure
            purpose pursue push put puzzle qualify quality quantity quarter queen quest question
            quick quickly quiet quietly quit quite quote race racial rack radar radiation radical
            radio rail rain raise rally ranch random range rank rapid rapidly rare rarely rat rate
            rather rating ratio rational raw reach react reaction read reader readily reading ready
            real reality realize really realm rear reason reasonable recall receive recent recently
            recipe recipient recognize recommend record recover recovery recruit red reduce reduction
            refer reference reflect reform refrigerator refuse regard regardless regime region regional
            register regret regular regularly regulate regulation reinforce reject relate relation
            relationship relative relatively relax release relevant reliable relief religion religious
            rely remain remaining remark remarkable remember remind remote remove render renew rent
            repair repeat replace reply report represent representative reproduce republic reputation
            request require requirement rescue research researcher resemble reservation reserve
            resident resist resistance resolve resort resource respect respond response responsibility
            responsible rest restaurant restore restrict restriction result resume retail retain
            retire retirement retreat return reveal revenue reverse review revise revision revolution
            reward rhythm ribbon rice rich rid ride rider ridge rifle right rigid ring riot rip rise
            risk ritual rival river road roar roast rob rock rocket rod role roll roman romantic roof
            room root rope rose rough roughly round route routine row royal rub rubber rubbish rude
            rug ruin rule ruler rumor run runner rural rush russian sack sacred sad safe safely safety
            sail sake salad salary sale sales salt same sample sanction sand sandwich satellite
            satisfy saturday sauce save saving say scale scan scandal scare scenario scene schedule
            scheme scholar scholarship school science scientific scientist scope score scratch scream
            screen script sea seal search season seat second secondary secret secretary section
            sector secure security see seed seek seem segment seize select selection self sell senate
            senator send senior sense sensitive sentence separate september sequence series serious
            seriously servant serve service session set setting settle settlement seven several
            severe sew sex shade shadow shake shall shallow shame shape share sharp she sheep sheer
            sheet shelf shell shelter shift shine ship shirt shock shoe shoot shop shopping shore
            short shortly shot should shoulder shout show shower shrink shrug shut shy sick side sigh
            sight sign signal signature significance significant silence silent silk silly silver
            similar similarly simple simply sin since sing singer single sink sir sister sit site
            situation six size ski skill skin skip skirt sky slam slap slave sleep slice slide slight
            slightly slim slip slope slot slow slowly small smart smash smell smile smoke smooth snap
            snow so soak soap soccer social society sock soft software soil solar soldier sole solely
            solid solution solve some somebody somehow someone something sometimes somewhat somewhere
            son song soon sophisticated sorry sort soul sound soup source south southern space span
            spare spark speak speaker special specialist species specific specifically specify
            spectrum speech speed spell spend sphere spice spider spill spin spine spirit spiritual
            spite split spoil spoke sponsor spoon sport spot spouse spray spread spring spy squad
            square squeeze stability stable stack stadium staff stage stair stake stamp stand
            standard standing star stare start state statement station statistics statue status stay
            steady steak steal steam steel steep steer stem step stick stiff still stimulate stir
            stock stomach stone stop storage store storm story stove straight strain strand strange
            stranger strategic strategy straw stream street strength strengthen stress stretch strict
            strictly strike string strip stroke strong strongly structure struggle student studio
            study stuff stumble stupid style subject submit subsequent substance substantial subtle
            suburb succeed success successful successfully such suck sudden suddenly suffer
            sufficient sugar suggest suggestion suicide suit suitable suite sum summarize summary
            summer summit sun sunday super superior supermarket supervise supply support supporter
            suppose supposed supreme sure surely surface surgeon surgery surprise surprised surprising
            surround survey survival survive survivor suspect suspend sustain swallow swear sweat
            sweep sweet swell swim swing switch symbol symptom system table tablet tackle tag tail
            take tale talent talk tall tank tap tape target task taste tax taxi tea teach teacher team
            tear tease technical technique technology teen teenager telephone telescope television
            tell temper temperature temple temporary ten tend tendency tennis tense tent term
            terminal terms terrible terribly territory terror terrorism terrorist test testify
            testimony text texture than thank thanks that the theater their them theme themselves
            then theory therapy there therefore these they thick thin thing think thinking third
            thirty this those though thought thousand thread threat threaten three threshold throat
            through throughout throw thumb thus ticket tide tie tight tile till timber time timeline
            tiny tip tire tired tissue title to tobacco today toe together toilet token tolerate
            tomato tomorrow tone tongue tonight too tool tooth top topic toss total totally touch
            tough tour tournament toward towards tower town toy trace track trade tradition
            traditional traffic tragedy trail train trainer training trait transaction transfer
            transform transition translate translation transmit transport trap trash travel tray treat
            treatment treaty tree tremendous trend trial tribe trick trigger trim trip triumph troop
            tropical trouble truck true truly trust truth try tube tuck tuesday tumor tune tunnel
            turkey turn twelve twenty twice twin twist two type typical typically ugly ultimate
            ultimately unable uncle under undergo understand understanding undertake undo uniform
            union unique unit unite united universe university unknown unless unlike unlikely until
            unusual up update upgrade upon upper upset urban urge us use used useful user usual
            usually utility utilize vacation vacuum valid validate valley valuable value van vanish
            variable variation variety various vary vast vegetable vehicle vendor venture venue verb
            verbal verify version versus vertical very vessel veteran via viable vibrant victim
            victory video view viewer village violate violation violence violent virtual virtually
            virtue virus visible vision visit visitor visual vital vitamin voice void volume voluntary
            volunteer vote voter vs vulnerable wage waist wait wake walk wall wander want war warm
            warn warning warrant warrior wash waste watch water wave way we weak wealth wealthy
            weapon wear weather weave web website wedding wednesday week weekend weekly weigh weight
            weird welcome welfare well west western wet whale what whatever wheat wheel when whenever
            where whereas wherever whether which while whip whisper white who whoever whole whom
            whose why wide widely widen widespread widow width wife wild will willing win wind window
            wine wing winner winter wipe wire wisdom wise wish with withdraw within without witness
            wolf woman wonder wonderful wood wooden wool word work worker working workout works
            workshop world worried worry worse worst worth would wound wrap wrist write writer
            writing wrong yard yeah year yell yellow yes yesterday yet yield you young your yours
            yourself youth zero zone
        """.trimIndent()
        raw.split(Regex("\\s+")).filter { it.isNotBlank() }.map { it.lowercase() }.toHashSet()
    }

    private val thesaurusMap: Map<String, List<String>> = mapOf(
        "good" to listOf("great", "excellent", "solid", "reliable", "effective"),
        "bad" to listOf("poor", "weak", "inferior", "flawed", "adverse"),
        "fast" to listOf("quick", "rapid", "swift", "brisk", "efficient"),
        "slow" to listOf("gradual", "steady", "leisurely", "delayed", "unhurried"),
        "big" to listOf("large", "major", "substantial", "extensive", "massive"),
        "small" to listOf("compact", "minor", "modest", "concise", "minimal"),
        "make" to listOf("create", "build", "produce", "compose", "generate"),
        "use" to listOf("utilize", "apply", "employ", "adopt", "leverage"),
        "show" to listOf("display", "present", "demonstrate", "reveal", "illustrate"),
        "important" to listOf("critical", "essential", "key", "significant", "vital"),
        "change" to listOf("modify", "update", "adjust", "revise", "transform"),
        "help" to listOf("assist", "support", "aid", "facilitate", "enable"),
        "clear" to listOf("transparent", "explicit", "lucid", "distinct", "plain"),
        "smart" to listOf("clever", "intelligent", "capable", "sharp", "efficient"),
        "plan" to listOf("strategy", "roadmap", "blueprint", "proposal", "schedule"),
        "result" to listOf("outcome", "effect", "finding", "output", "conclusion"),
        "team" to listOf("group", "crew", "squad", "unit", "collective"),
        "work" to listOf("task", "project", "effort", "operation", "craft"),
        "new" to listOf("fresh", "modern", "novel", "recent", "updated"),
        "old" to listOf("legacy", "classic", "prior", "previous", "vintage")
    )

    fun synonymsFor(word: String): List<String> {
        val clean = word.trim().lowercase().trim { !it.isLetter() }
        return thesaurusMap[clean] ?: emptyList()
    }

    fun isWordValid(word: String, customDictionary: Set<String> = emptySet()): Boolean {
        val clean = word.lowercase().trim { !it.isLetter() }
        if (clean.length <= 1) return true
        if (dictionaryWords.contains(clean)) return true
        if (customDictionary.any { it.equals(clean, ignoreCase = true) }) return true
        // Simple suffix normalization
        val stems = listOfNotNull(
            clean.removeSuffix("s").takeIf { clean.endsWith("s") },
            clean.removeSuffix("es").takeIf { clean.endsWith("es") },
            clean.removeSuffix("ed").takeIf { clean.endsWith("ed") },
            clean.removeSuffix("d").takeIf { clean.endsWith("ed") },
            clean.removeSuffix("ing").takeIf { clean.endsWith("ing") },
            clean.removeSuffix("ly").takeIf { clean.endsWith("ly") }
        )
        return stems.any { dictionaryWords.contains(it) }
    }

    fun suggestCorrections(word: String, customDictionary: Set<String> = emptySet()): List<String> {
        val target = word.lowercase()
        val candidates = (dictionaryWords + customDictionary.map { it.lowercase() })
            .filter { kotlin.math.abs(it.length - target.length) <= 2 }
        return candidates
            .map { it to levenshtein(target, it) }
            .filter { it.second in 1..2 }
            .sortedWith(compareBy({ it.second }, { kotlin.math.abs(it.first.length - target.length) }))
            .take(5)
            .map { it.first }
    }

    fun checkText(text: String, customDictionary: Set<String> = emptySet()): ProofingReport {
        val spelling = mutableListOf<SpellingIssue>()
        val wordRegex = Regex("[A-Za-z]{2,}")
        var count = 0
        for (match in wordRegex.findAll(text)) {
            count++
            val token = match.value
            if (!isWordValid(token, customDictionary)) {
                spelling += SpellingIssue(
                    word = token,
                    startIndex = match.range.first,
                    suggestions = suggestCorrections(token, customDictionary)
                )
            }
        }
        val grammar = mutableListOf<GrammarIssue>()
        if (text.contains("  ")) {
            grammar += GrammarIssue("Double space detected", "  ", " ")
        }
        val repeatedWord = Regex("\\b([A-Za-z]+)\\s+\\1\\b", RegexOption.IGNORE_CASE).find(text)
        if (repeatedWord != null) {
            grammar += GrammarIssue(
                message = "Repeated word \"${repeatedWord.groupValues[1]}\"",
                excerpt = repeatedWord.value,
                replacement = repeatedWord.groupValues[1]
            )
        }
        if (Regex("\\ba\\s+[aeiouAEIOU]").containsMatchIn(text)) {
            grammar += GrammarIssue("Article mismatch: consider \"an\" before vowel sound", "a ...")
        }
        val sentenceLower = Regex("^[a-z]|[.!?]\\s+[a-z]").find(text.trim())
        if (sentenceLower != null) {
            grammar += GrammarIssue("Sentence capitalization suggested", sentenceLower.value)
        }
        return ProofingReport(spellingIssues = spelling, grammarIssues = grammar, wordCount = count)
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = i - 1
            dp[0] = i
            for (j in 1..b.length) {
                val cur = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev else 1 + minOf(dp[j], dp[j - 1], prev)
                prev = cur
            }
        }
        return dp[b.length]
    }
}
