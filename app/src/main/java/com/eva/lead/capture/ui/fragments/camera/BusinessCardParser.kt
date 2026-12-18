package com.eva.lead.capture.ui.fragments.camera

import java.util.Locale

data class OcrLine(
    val text: String,
    val top: Int = 0,
    val left: Int = 0,
    val height: Int = 0,
    val width: Int = 0,
)

object BusinessCardParser {

    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val URL_REGEX = Regex(
        """(?i)(?:https?://|www\.)[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+(?:/[^\s]*)?|\b[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*\.(?:com|net|org|io|co|ai|in|us|uk|de|ca|au|biz|info|tech|edu|gov)(?:\.[A-Za-z]{2})?(?:/[^\s]*)?\b"""
    )
    private val PHONE_REGEX = Regex("""(?:\+?\d[\d\s\-().]{7,}\d)""")
    private val FAX_PREFIX_REGEX = Regex("""(?i)\b(?:fax|f)\s*:""")
    private val PHONE_LABEL_REGEX = Regex("""(?i)^(?:tel|telephone|phone|ph|mob|mobile|cell|office|direct|call|t|p|m)\s*[:.\-]?\s*""")
    private val NAME_LABEL_REGEX = Regex("""(?i)^(?:name|full\s*name|contact)\s*[:\-]\s*(.+)$""")
    private val COMPANY_LABEL_REGEX = Regex("""(?i)^(?:company|organization|org|firm|employer)\s*[:\-]\s*(.+)$""")
    private val TITLE_LABEL_REGEX = Regex("""(?i)^(?:title|job\s*title|designation|role|position)\s*[:\-]\s*(.+)$""")
    private val EMAIL_LABEL_REGEX = Regex("""(?i)^(?:e-?mail|mail)\s*[:\-]\s*""")
    private val WEBSITE_LABEL_REGEX = Regex("""(?i)^(?:web|website|site|url)\s*[:\-]\s*""")
    private val ADDRESS_LABEL_REGEX = Regex("""(?i)^(?:addr|address|office|location)\s*[:\-]\s*(.+)$""")

    private val HONORIFIC_PREFIXES = setOf(
        "mr", "mrs", "ms", "miss", "dr", "prof", "er", "sir", "madam", "ca", "adv"
    )
    private val NAME_SUFFIXES = setOf(
        "jr", "sr", "ii", "iii", "iv", "phd", "md", "mba", "cpa", "pmp", "esq"
    )
    private val FREE_EMAIL_DOMAINS = setOf(
        "gmail", "yahoo", "ymail", "outlook", "hotmail", "live", "msn",
        "icloud", "me", "aol", "proton", "protonmail", "zoho", "rediffmail", "gmx"
    )

    private val COMPANY_KEYWORDS = setOf(
        "ltd", "llc", "llp", "inc", "corp", "corporation", "company", "co",
        "pvt", "private", "limited", "gmbh", "plc", "group", "holdings",
        "ventures", "partners", "associates", "foundation", "institute",
        "university", "college", "hospital", "clinic", "bank", "labs", "lab",
        "studio", "studios", "agency", "media", "digital", "global",
        "international", "solutions", "services", "technologies", "technology",
        "tech", "systems", "enterprises", "enterprise", "consulting",
        "consultancy", "software", "development", "edutech", "infotech",
        "industries", "manufacturing", "logistics", "healthcare", "pharma",
        "telecom", "network", "networks", "cloud", "robotics", "analytics",
        "security", "financial", "capital", "realty", "properties", "foods",
        "motors", "retail", "commerce", "hub", "works", "communications"
    )

    private val JOB_TITLE_KEYWORDS = setOf(
        "ceo", "cto", "cfo", "coo", "cmo", "cio", "chro", "cpo", "ciso",
        "vp", "svp", "evp", "avp", "president", "founder", "cofounder",
        "co-founder", "owner", "partner", "proprietor", "director",
        "head", "lead", "leader", "manager", "gm", "executive", "officer",
        "engineer", "developer", "architect", "programmer", "scientist",
        "analyst", "consultant", "specialist", "coordinator", "administrator",
        "admin", "supervisor", "superintendent", "associate", "assistant",
        "representative", "rep", "intern", "trainee", "designer", "strategist",
        "advisor", "counsel", "attorney", "advocate", "professor", "lecturer",
        "instructor", "trainer", "technician", "operator", "editor", "writer",
        "producer", "recruiter", "accountant", "auditor", "controller",
        "treasurer", "secretary", "clerk", "agent", "broker", "realtor",
        "pharmacist", "nurse", "therapist", "principal", "dean", "chairman",
        "chairperson", "trustee", "chief", "general", "managing", "regional",
        "senior", "junior", "staff", "team"
    )

    private val JOB_TITLE_MULTI_PHRASES = listOf(
        "vice president", "managing director", "general manager",
        "project manager", "product manager", "program manager",
        "account manager", "sales manager", "marketing manager",
        "business development", "human resources", "software engineer",
        "data scientist", "chief executive", "chief technology",
        "chief operating", "chief financial", "team lead", "tech lead",
        "managing partner", "senior manager", "assistant manager"
    )

    private val ADDRESS_KEYWORDS = setOf(
        "street", "st", "road", "rd", "avenue", "ave", "boulevard", "blvd",
        "lane", "ln", "drive", "dr", "suite", "ste", "floor", "flr", "fl",
        "building", "bldg", "tower", "plaza", "park", "sector", "block",
        "plot", "phase", "colony", "nagar", "marg", "complex", "cross",
        "noida", "delhi", "new delhi", "bangalore", "bengaluru", "mumbai",
        "gurgaon", "gurugram", "hyderabad", "chennai", "pune", "kolkata",
        "india", "usa", "uk", "canada", "california", "texas", "york"
    )

    private val EXCLUDE_NON_ENTITY_REGEX = listOf(
        Regex("""(?i)blood\s*group"""),
        Regex("""(?i)\b(?:emp|employee)\s*(?:id|no|number)\b"""),
        Regex("""(?i)\bid\s*:"""),
        Regex("""(?i)\bemergency\b"""),
        Regex("""(?i)\bfax\b"""),
        Regex("""(?i)\bgstin\b|\bpan\b|\bcin\b""")
    )

    fun parse(rawLines: List<OcrLine>): Map<String, String> {
        val info = linkedMapOf<String, String>()
        val lines = rawLines
            .map { it.copy(text = normalizeWhitespace(it.text)) }
            .filter { it.text.length >= 2 && it.text.any { ch -> ch.isLetterOrDigit() } }
            .sortedWith(compareBy({ it.top }, { it.left }))

        if (lines.isEmpty()) return info

        val consumedIndices = mutableSetOf<Int>()

        extractContactDetails(lines, info, consumedIndices)
        extractAddress(lines, info, consumedIndices)
        extractBloodGroup(lines, info, consumedIndices)
        extractEmployeeId(lines, info, consumedIndices)
        extractLabeledFields(lines, info, consumedIndices)

        val remainingLines = lines.indices
            .filter { it !in consumedIndices }
            .map { it to lines[it] }

        extractJobTitle(remainingLines, info, consumedIndices)

        val entityCandidates = lines.indices
            .filter { it !in consumedIndices }
            .map { it to lines[it] }
            .filter { (_, line) -> isEntityCandidate(line.text) }

        val emailDomainRoot = extractDomainRoot(info["email"]?.substringAfter("@"))
        val websiteDomainRoot = extractDomainRoot(
            info["website"]
                ?.removePrefix("https://")
                ?.removePrefix("http://")
                ?.substringBefore("/")
        )
        val domainHints = listOfNotNull(emailDomainRoot, websiteDomainRoot)
            .filter { it.length >= 3 && it !in FREE_EMAIL_DOMAINS }
            .distinct()

        val emailLocalTokens = extractEmailLocalTokens(info["email"])

        // Resolve person name first if explicitly confident, or resolve company vs person together
        val jobTitleIndex = lines.indexOfFirst { it.text.equals(info["job_title"], ignoreCase = true) }

        val companyPick = if (!info.containsKey("company")) {
            pickBestCompany(entityCandidates, domainHints, emailLocalTokens, jobTitleIndex)
        } else null

        companyPick?.let { (_, line) ->
            info["company"] = line.text
            info["company_name"] = line.text
        }

        val nameCandidates = if (companyPick != null) {
            entityCandidates.filter { it.first != companyPick.first }
        } else {
            entityCandidates
        }

        if (!info.containsKey("name")) {
            val namePick = pickBestPersonName(nameCandidates, domainHints, emailLocalTokens, jobTitleIndex)
            if (namePick != null) {
                populatePersonName(namePick.second.text, info)
            }
        }

        // If company still missing and there's an unused candidate left after picking name
        if (!info.containsKey("company")) {
            val pickedNameText = info["name"]
            val fallbackCompany = entityCandidates.firstOrNull { (_, line) ->
                !line.text.equals(pickedNameText, ignoreCase = true) &&
                    !line.text.equals(info["job_title"], ignoreCase = true) &&
                    line.text.length >= 2 &&
                    EXCLUDE_NON_ENTITY_REGEX.none { it.containsMatchIn(line.text) }
            }
            fallbackCompany?.second?.text?.let {
                info["company"] = it
                info["company_name"] = it
            }
        }

        return info
    }

    private fun extractContactDetails(
        lines: List<OcrLine>,
        info: MutableMap<String, String>,
        consumedIndices: MutableSet<Int>,
    ) {
        var nonFaxPhoneFound = false

        lines.forEachIndexed { index, line ->
            val raw = line.text
            var matchedSomethingOnLine = false

            // Email
            EMAIL_REGEX.find(raw)?.let { match ->
                val email = match.value.lowercase(Locale.US)
                if (isValidEmail(email) && !info.containsKey("email")) {
                    info["email"] = email
                }
                matchedSomethingOnLine = true
            }

            // Website (strip email addresses from line first so email domains aren't misread as websites)
            val withoutEmails = EMAIL_REGEX.replace(raw, " ")
            val withoutWebLabel = WEBSITE_LABEL_REGEX.replace(withoutEmails, "").trim()
            URL_REGEX.find(withoutWebLabel)?.let { match ->
                var website = match.value.trim().trimEnd('.', ',', ';').lowercase(Locale.US)
                if (!website.startsWith("http://") && !website.startsWith("https://")) {
                    website = "https://$website"
                }
                if (!info.containsKey("website")) {
                    info["website"] = website
                }
                matchedSomethingOnLine = true
            }

            // Phone
            val isFaxLine = FAX_PREFIX_REGEX.containsMatchIn(raw)
            val strippedPhoneLabel = PHONE_LABEL_REGEX.replace(
                EMAIL_LABEL_REGEX.replace(raw, ""),
                ""
            )
            val phoneMatch = PHONE_REGEX.find(strippedPhoneLabel)
            if (phoneMatch != null) {
                val candidate = phoneMatch.value.trim()
                val digits = candidate.replace(Regex("[^0-9]"), "")
                if (digits.length in 10..15) {
                    if (!isFaxLine && !nonFaxPhoneFound) {
                        info["phone"] = candidate
                        info["phone_number"] = candidate
                        nonFaxPhoneFound = true
                    } else if (!info.containsKey("phone")) {
                        info["phone"] = candidate
                        info["phone_number"] = candidate
                    }
                    matchedSomethingOnLine = true
                }
            }

            if (matchedSomethingOnLine) {
                // Only consume the whole line if there isn't substantial non-contact text left
                val residual = URL_REGEX.replace(
                    PHONE_REGEX.replace(withoutEmails, " "),
                    " "
                )
                    .replace(PHONE_LABEL_REGEX, "")
                    .replace(EMAIL_LABEL_REGEX, "")
                    .replace(WEBSITE_LABEL_REGEX, "")
                    .replace(Regex("[:|/,\\-•]+"), " ")
                    .trim()
                if (residual.count { it.isLetter() } < 3) {
                    consumedIndices.add(index)
                }
            }
        }
    }

    private fun extractAddress(
        lines: List<OcrLine>,
        info: MutableMap<String, String>,
        consumedIndices: MutableSet<Int>,
    ) {
        val addressParts = mutableListOf<String>()
        lines.forEachIndexed { index, line ->
            if (index in consumedIndices) return@forEachIndexed
            val text = line.text
            ADDRESS_LABEL_REGEX.matchEntire(text)?.let { match ->
                val value = match.groupValues[1].trim()
                if (value.isNotEmpty()) {
                    addressParts.add(value)
                    consumedIndices.add(index)
                }
                return@forEachIndexed
            }

            val tokens = tokenizeWords(text)
            val firstWordLower = text.trim().substringBefore(" ").trimEnd('.').lowercase(Locale.US)
            val startsWithHonorific = firstWordLower in HONORIFIC_PREFIXES
            val addressTokens = if (startsWithHonorific) tokens.drop(1) else tokens
            val addressKeywordHits = addressTokens.count { it in ADDRESS_KEYWORDS }
            val hasNumber = text.any { it.isDigit() }
            val hasPostalCode = Regex("""\b\d{5,6}\b""").containsMatchIn(text)
            val startsWithStreetNumber = Regex("""^\d{1,5}[A-Za-z]?(?:[/\-]\d+)?\s+[A-Za-z]+""").containsMatchIn(text)

            if ((addressKeywordHits >= 1 && hasNumber) ||
                (addressKeywordHits >= 2 && text.contains(",")) ||
                (hasPostalCode && text.count { it.isLetter() } >= 3) ||
                (startsWithStreetNumber && addressKeywordHits >= 1)
            ) {
                addressParts.add(text)
                consumedIndices.add(index)
            }
        }
        if (addressParts.isNotEmpty()) {
            info["address"] = addressParts.joinToString(", ")
        }
    }

    private fun extractBloodGroup(
        lines: List<OcrLine>,
        info: MutableMap<String, String>,
        consumedIndices: MutableSet<Int>,
    ) {
        val pattern = Regex("""(?i)blood\s*group\s*:?\s*([ABO][+-](?:ve)?)""")
        lines.forEachIndexed { index, line ->
            pattern.find(line.text)?.let { match ->
                info["bloodGroup"] = match.groupValues[1]
                consumedIndices.add(index)
                return
            }
        }
    }

    private fun extractEmployeeId(
        lines: List<OcrLine>,
        info: MutableMap<String, String>,
        consumedIndices: MutableSet<Int>,
    ) {
        val labeledEmpPattern = Regex("""(?i)(?:emp|employee)\s*(?:id|no|number)?\s*:?\s*([A-Za-z0-9\-]{2,15})""")
        val labeledIdPattern = Regex("""(?i)\bid\s*:\s*([A-Za-z0-9\-]{2,15})""")
        lines.forEachIndexed { index, line ->
            val match = labeledEmpPattern.find(line.text) ?: labeledIdPattern.find(line.text)
            if (match != null) {
                info["empId"] = match.groupValues[1]
                consumedIndices.add(index)
                return
            }
        }
    }

    private fun extractLabeledFields(
        lines: List<OcrLine>,
        info: MutableMap<String, String>,
        consumedIndices: MutableSet<Int>,
    ) {
        lines.forEachIndexed { index, line ->
            if (index in consumedIndices) return@forEachIndexed
            val text = line.text

            NAME_LABEL_REGEX.matchEntire(text)?.let { match ->
                populatePersonName(match.groupValues[1].trim(), info)
                consumedIndices.add(index)
                return@forEachIndexed
            }
            COMPANY_LABEL_REGEX.matchEntire(text)?.let { match ->
                val company = match.groupValues[1].trim()
                if (company.isNotEmpty()) {
                    info["company"] = company
                    info["company_name"] = company
                    consumedIndices.add(index)
                }
                return@forEachIndexed
            }
            TITLE_LABEL_REGEX.matchEntire(text)?.let { match ->
                val title = match.groupValues[1].trim()
                if (title.isNotEmpty()) {
                    info["job_title"] = title
                    info["designation"] = title
                    consumedIndices.add(index)
                }
                return@forEachIndexed
            }
        }
    }

    private fun extractJobTitle(
        candidates: List<Pair<Int, OcrLine>>,
        info: MutableMap<String, String>,
        consumedIndices: MutableSet<Int>,
    ) {
        if (info.containsKey("job_title")) return

        var bestCandidate: Pair<Int, OcrLine>? = null
        var bestScore = 0

        for (pair in candidates) {
            val text = pair.second.text
            if (EXCLUDE_NON_ENTITY_REGEX.any { it.containsMatchIn(text) }) continue
            if (text.length > 60) continue

            val score = scoreJobTitle(text)
            if (score > bestScore) {
                bestScore = score
                bestCandidate = pair
            }
        }

        if (bestCandidate != null && bestScore >= 20) {
            val title = bestCandidate.second.text
            info["job_title"] = title
            info["designation"] = title
            consumedIndices.add(bestCandidate.first)
        }
    }

    private fun scoreJobTitle(text: String): Int {
        val lower = text.lowercase(Locale.US)
        val tokens = tokenizeWords(text)
        if (tokens.isEmpty() || tokens.size > 7) return 0

        // Avoid classifying company names like "Acme Technologies Pvt Ltd" as job titles
        if (tokens.any { it in setOf("ltd", "llc", "llp", "inc", "corp", "pvt", "limited", "solutions", "technologies", "systems", "enterprises", "industries") }) {
            return 0
        }

        var score = 0
        if (JOB_TITLE_MULTI_PHRASES.any { lower.contains(it) }) {
            score += 45
        }
        val titleWordHits = tokens.count { it in JOB_TITLE_KEYWORDS }
        score += titleWordHits * 22

        // Strong role connectors like "VP of Sales", "Head of Marketing", "CEO & Founder"
        if (titleWordHits >= 1 && (lower.contains(" of ") || lower.contains(" & ") || lower.contains("/"))) {
            score += 15
        }
        // Short 1-3 word exact role acronyms/titles like "CEO", "Founder", "CTO"
        if (tokens.size == 1 && titleWordHits == 1) {
            score += 15
        }
        return score
    }

    private fun pickBestCompany(
        candidates: List<Pair<Int, OcrLine>>,
        domainHints: List<String>,
        emailLocalTokens: List<String>,
        jobTitleIndex: Int,
    ): Pair<Int, OcrLine>? {
        if (candidates.isEmpty()) return null

        var best: Pair<Int, OcrLine>? = null
        var bestScore = Int.MIN_VALUE

        for ((index, line) in candidates) {
            val text = line.text
            val tokens = tokenizeWords(text)
            if (tokens.isEmpty()) continue

            var score = 0
            val keywordHits = tokens.count { it in COMPANY_KEYWORDS }
            score += keywordHits * 35

            if (matchesDomainHints(text, domainHints)) {
                score += 50
            }
            if (text.contains("&") || text.contains("®") || text.contains("™")) {
                score += 15
            }
            if (tokens.size == 1 && text.length >= 2) {
                score += 15
            }
            if (isAllUpperWords(text) && keywordHits == 0 && !matchesEmailLocal(text, emailLocalTokens)) {
                score += 10
            }
            if (index == 0) {
                score += 5
            }

            // Penalize if it looks strongly like a person's name or sits directly above job title without company indicators
            if (keywordHits == 0 && !matchesDomainHints(text, domainHints)) {
                if (matchesEmailLocal(text, emailLocalTokens)) {
                    score -= 55
                }
                if (isLikelyPersonNameShape(text)) {
                    score -= 20
                }
                if (jobTitleIndex >= 0 && index == jobTitleIndex - 1) {
                    score -= 25
                }
            }

            if (score > bestScore) {
                bestScore = score
                best = index to line
            }
        }

        // Require at least a positive company signal unless there are 2+ candidates and a clear leader
        return if (bestScore > 0) best else null
    }

    private fun pickBestPersonName(
        candidates: List<Pair<Int, OcrLine>>,
        domainHints: List<String>,
        emailLocalTokens: List<String>,
        jobTitleIndex: Int,
    ): Pair<Int, OcrLine>? {
        if (candidates.isEmpty()) return null

        val maxHeight = candidates.maxOfOrNull { it.second.height } ?: 0
        var best: Pair<Int, OcrLine>? = null
        var bestScore = Int.MIN_VALUE

        for ((index, line) in candidates) {
            val text = line.text
            val tokens = tokenizeWords(text)
            if (tokens.isEmpty()) continue

            var score = 0
            val hasCompanyKeyword = tokens.any { it in COMPANY_KEYWORDS }
            val hasDigits = text.any { it.isDigit() }
            val domainMatch = matchesDomainHints(text, domainHints)

            if (hasCompanyKeyword) score -= 60
            if (hasDigits) score -= 50
            if (domainMatch && !matchesEmailLocal(text, emailLocalTokens)) score -= 45

            if (matchesEmailLocal(text, emailLocalTokens)) {
                score += 60
            }

            if (isLikelyPersonNameShape(text)) {
                score += 35
            } else if (tokens.size in 2..3 && tokens.all { it.all(Char::isLetter) }) {
                score += 20
            } else if (tokens.size == 1) {
                score -= 10
            }

            if (jobTitleIndex >= 0 && index == jobTitleIndex - 1) {
                score += 25
            } else if (jobTitleIndex >= 0 && index in (jobTitleIndex - 2)..(jobTitleIndex - 1)) {
                score += 10
            }

            if (maxHeight > 0 && line.height >= (maxHeight * 0.85f)) {
                score += 10
            }

            if (score > bestScore) {
                bestScore = score
                best = index to line
            }
        }

        return if (bestScore > -20) best else null
    }

    private fun populatePersonName(rawName: String, info: MutableMap<String, String>) {
        val cleaned = normalizeWhitespace(rawName)
            .replace(Regex("""[,;|]+$"""), "")
            .trim()
        if (cleaned.isEmpty()) return

        val rawWords = cleaned.split(" ").filter { it.isNotBlank() }.toMutableList()

        // Strip leading honorific when full name follows
        if (rawWords.size >= 2) {
            val firstClean = rawWords.first().trimEnd('.').lowercase(Locale.US)
            if (firstClean in HONORIFIC_PREFIXES) {
                rawWords.removeAt(0)
            }
        }

        // Strip trailing credentials/suffixes (e.g., ", MBA", "PhD")
        while (rawWords.size >= 2) {
            val lastClean = rawWords.last().trim('.', ',').lowercase(Locale.US)
            if (lastClean in NAME_SUFFIXES) {
                rawWords.removeAt(rawWords.lastIndex)
            } else {
                break
            }
        }

        if (rawWords.isEmpty()) return

        val formattedWords = rawWords.map { word ->
            val stripped = word.trimEnd(',')
            if (stripped.length > 1 && stripped.all { !it.isLetter() || it.isUpperCase() }) {
                stripped.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
            } else {
                stripped
            }
        }

        info["name"] = formattedWords.joinToString(" ")
        info["first_name"] = formattedWords.first()
        if (formattedWords.size >= 2) {
            info["last_name"] = formattedWords.drop(1).joinToString(" ")
        }
    }

    private fun isEntityCandidate(text: String): Boolean {
        if (EXCLUDE_NON_ENTITY_REGEX.any { it.containsMatchIn(text) }) return false
        if (text.contains("@")) return false
        if (text.length !in 2..65) return false

        val letters = text.count { it.isLetter() }
        val nonSpace = text.count { !it.isWhitespace() }
        if (nonSpace == 0) return false
        return letters >= (nonSpace * 0.55f)
    }

    private fun isLikelyPersonNameShape(text: String): Boolean {
        val cleaned = text.replace(Regex("""[,]+"""), " ").trim()
        val words = cleaned.split(Regex("""\s+""")).filter { it.isNotBlank() }.toMutableList()
        if (words.isEmpty()) return false

        if (words.size >= 2 && words.first().trimEnd('.').lowercase(Locale.US) in HONORIFIC_PREFIXES) {
            words.removeAt(0)
        }
        while (words.size >= 2 && words.last().trim('.', ',').lowercase(Locale.US) in NAME_SUFFIXES) {
            words.removeAt(words.lastIndex)
        }

        if (words.size !in 2..4) return false

        val allNameWords = words.all { word ->
            val stripped = word.trim('.')
            stripped.isNotEmpty() &&
                stripped.all { it.isLetter() || it == '-' || it == '\'' } &&
                stripped.first().isUpperCase()
        }
        if (!allNameWords) return false

        return words.none { it.trim('.').lowercase(Locale.US) in COMPANY_KEYWORDS }
    }

    private fun isAllUpperWords(text: String): Boolean {
        val letters = text.filter { it.isLetter() }
        return letters.length >= 2 && letters.all { it.isUpperCase() }
    }

    private fun matchesDomainHints(text: String, domainHints: List<String>): Boolean {
        if (domainHints.isEmpty()) return false
        val normalizedText = text.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        val tokens = tokenizeWords(text).filter { it.length >= 3 && it !in COMPANY_KEYWORDS }
        return domainHints.any { domain ->
            normalizedText.contains(domain) ||
                domain.contains(normalizedText) && normalizedText.length >= 3 ||
                tokens.any { token -> domain.contains(token) }
        }
    }

    private fun matchesEmailLocal(text: String, emailLocalTokens: List<String>): Boolean {
        if (emailLocalTokens.isEmpty()) return false
        val lineTokens = tokenizeWords(text).filter { it !in HONORIFIC_PREFIXES && it !in NAME_SUFFIXES }
        if (lineTokens.isEmpty()) return false

        // Match full tokens or first-initial + last-name (e.g., "jdoe" vs "John Doe")
        val directMatches = lineTokens.count { lt ->
            emailLocalTokens.any { et -> et == lt || (lt.length >= 3 && et.contains(lt)) }
        }
        if (directMatches >= 1 && lineTokens.size in 1..4) return true

        if (lineTokens.size >= 2 && emailLocalTokens.size == 1) {
            val local = emailLocalTokens.first()
            val initialPlusLast = "${lineTokens.first().first()}${lineTokens.last()}"
            if (local == initialPlusLast) return true
        }
        return false
    }

    private fun extractEmailLocalTokens(email: String?): List<String> {
        val local = email?.substringBefore("@")?.lowercase(Locale.US) ?: return emptyList()
        return local.split(Regex("""[._\-0-9]+"""))
            .map { it.trim() }
            .filter { it.length >= 2 }
    }

    private fun extractDomainRoot(host: String?): String? {
        if (host.isNullOrBlank()) return null
        val cleanHost = host.lowercase(Locale.US).removePrefix("www.")
        val firstPart = cleanHost.substringBefore(".")
        return firstPart.replace(Regex("[^a-z0-9]"), "").takeIf { it.isNotEmpty() }
    }

    private fun tokenizeWords(text: String): List<String> {
        return text.lowercase(Locale.US)
            .split(Regex("""[^a-z0-9'\-]+"""))
            .map { it.trim('-', '\'') }
            .filter { it.isNotEmpty() }
    }

    private fun normalizeWhitespace(text: String): String {
        return text.replace(Regex("""\s+"""), " ").trim()
    }

    private fun isValidEmail(email: String): Boolean {
        return email.length > 5 &&
            email.count { it == '@' } == 1 &&
            EMAIL_REGEX.matches(email)
    }
}
