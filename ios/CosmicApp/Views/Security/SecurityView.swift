import SwiftUI

struct SecurityView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = SecurityViewModel()
    @State private var showClearSecurityConfirm = false
    @State private var showClearConfirm = false
    @State private var showKeyVault = false
    @State private var showSettings = false

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()

                if vm.isLoading {
                    VStack(spacing: 12) {
                        CosmicSpinner()
                        Text("Reading security status...")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)
                    }
                } else {
                    ScrollView {
                        LazyVStack(spacing: 16) {
                            statusHeader
                            ignitionKeyCard
                            securityDTCsCard
                            actionsCard
                            addKeyYourselfCard
                            keyCoverageCard
                            vehicleCoverageCard
                            adapterCard
                            blankKeyCard
                            if isHonda { hondaKeyCard }
                            keyCodeCard
                            keyVaultCard
                            legalCard

                            if !vm.aiExplanation.isEmpty {
                                AIInsightCard(text: vm.aiExplanation, isLoading: vm.isAnalyzing)
                                    .padding(.horizontal)
                            }
                        }
                        .padding(.vertical)
                    }
                }
            }
            .navigationTitle("Security")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        showSettings = true
                    } label: {
                        Image(systemName: "gearshape")
                    }
                    .foregroundColor(AppTheme.neonBlue)
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        Task { await vm.loadStatus() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                    .foregroundColor(AppTheme.neonBlue)
                    .disabled(vm.isLoading)
                }
            }
            .alert("Clear Security Codes?", isPresented: $showClearSecurityConfirm) {
                Button("Clear Security Codes", role: .destructive) {
                    Task { await vm.clearSecurityCodes() }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This will clear all security/immobilizer fault codes (B and U prefix DTCs). The vehicle may require a key relearn procedure after clearing. This is a standard diagnostic operation.")
            }
            .alert("Clear All Modules?", isPresented: $showClearConfirm) {
                Button("Clear All", role: .destructive) {
                    Task { await vm.clearAllModules() }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Clear fault codes from ECM, BCM, TCM, ABS, and SRS modules.")
            }
            .alert("Success", isPresented: Binding(get: { vm.successMessage != nil }, set: { if !$0 { vm.successMessage = nil } })) {
                Button("OK") { vm.successMessage = nil }
            } message: {
                Text(vm.successMessage ?? "")
            }
            .sheet(isPresented: $showKeyVault) { NavigationStack { KeyVaultView() } }
            .sheet(isPresented: $showSettings) { NavigationStack { SettingsView() } }
        .onAppear {
            vm.inject(obd: obdManager)
            Task { await vm.loadStatus() }
        }
    }

    // MARK: - Legal & key safety

    private var legalCard: some View {
        NavigationLink(destination: LegalView()) {
            HStack(spacing: 12) {
                Image(systemName: "doc.text.fill")
                    .foregroundColor(AppTheme.neonBlue)
                    .font(.system(size: 18))
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Legal & key safety")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text("Only program keys on a car you own or are allowed to work on. It can fail — and in rare cases affect starting. Read the terms, privacy and liability notes.")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textSecondary)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .foregroundColor(AppTheme.textDim)
                    .font(.system(size: 13, weight: .semibold))
            }
            .padding()
            .cosmicCard()
        }
        .buttonStyle(.plain)
        .padding(.horizontal)
    }

    // MARK: - My Keys (key vault)

    private var keyVaultCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("My Keys")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Save a photo of each key and which car it's for — so a locksmith has what they need.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            CosmicButton(title: "My keys", icon: "key.fill", style: .secondary) {
                showKeyVault = true
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Status Header

    private var statusHeader: some View {
        VStack(spacing: 12) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(immobilizerColor.opacity(0.15))
                        .frame(width: 60, height: 60)
                    Image(systemName: "lock.shield.fill")
                        .font(.system(size: 28))
                        .foregroundColor(immobilizerColor)
                }

                VStack(alignment: .leading, spacing: 4) {
                    Text("Security System")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text(vm.securityStatus.statusSummary)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                        .lineLimit(2)
                }
                Spacer()
            }

            if obdManager.isDemoMode {
                Text("Demo data — this is a simulated car, not yours.")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(AppTheme.statusWarning)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                Text("\"Unknown\" means the car didn't share it over OBD-II — not that it's OK.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }

            HStack {
                securityStatusItem("Immobilizer", value: vm.securityStatus.immobilizerState.rawValue, color: immobilizerColor)
                Divider().frame(height: 28).background(AppTheme.divider)
                securityStatusItem("Key Auth", value: vm.securityStatus.keyRecognition.rawValue, color: keyAuthColor)
                Divider().frame(height: 28).background(AppTheme.divider)
                securityStatusItem("Start Auth", value: vm.securityStatus.startAuthorization.rawValue, color: startAuthColor)
            }
        }
        .padding()
        .cosmicCard(elevated: true)
        .padding(.horizontal)
    }

    // MARK: - Ignition & Key Card

    private var ignitionKeyCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Ignition & Key Status")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)

            statusRow("Ignition Switch", value: vm.securityStatus.ignitionState.rawValue,
                      icon: "key.radiowaves.forward.fill", color: AppTheme.statusWarning)
            Divider().background(AppTheme.divider)
            statusRow("Key In Cylinder", value: vm.securityStatus.keyPinState.rawValue,
                      icon: "key.fill", color: AppTheme.neonBlue)
            Divider().background(AppTheme.divider)
            statusRow("Security Indicator", value: vm.securityStatus.securityIndicator.rawValue,
                      icon: "light.beacon.max.fill",
                      color: vm.securityStatus.securityIndicator == .off && obdManager.isDemoMode ? AppTheme.statusGood : (vm.securityStatus.securityIndicator == .unknown ? AppTheme.statusUnknown : AppTheme.statusWarning))
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Security DTCs

    private var securityDTCsCard: some View {
        Group {
            if !vm.securityStatus.immoDTCs.isEmpty {
                VStack(alignment: .leading, spacing: 8) {
                    Text("Security Fault Codes")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)

                    ForEach(vm.securityStatus.immoDTCs, id: \.self) { code in
                        HStack {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .foregroundColor(AppTheme.statusCritical)
                                .font(.system(size: 13))
                            Text(code)
                                .font(.system(size: 14, weight: .semibold, design: .monospaced))
                                .foregroundColor(AppTheme.textPrimary)
                        }
                    }
                }
                .padding()
                .cosmicCard()
                .padding(.horizontal)
            }
        }
    }

    // MARK: - Actions Card

    private var actionsCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Security Operations")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)

            Text("Standard diagnostic operations only. These do not program keys.")
                .font(.system(size: 11))
                .foregroundColor(AppTheme.textDim)

            VStack(spacing: 10) {
                CosmicButton(
                    title: "Clear Security Codes",
                    icon: "lock.shield.fill",
                    isLoading: vm.isClearingSecurity
                ) {
                    showClearSecurityConfirm = true
                }

                CosmicButton(
                    title: "Global Module Clear (ECM/BCM/ABS/SRS)",
                    icon: "trash.fill",
                    style: .destructive,
                    isLoading: vm.isClearingAll
                ) {
                    showClearConfirm = true
                }
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Which cars can it program a key for? (honest coverage)
    //
    // Only the six OEM groups with a real seed-key algorithm in the app
    // are named as supported, and only for older cars (mostly pre-2018).
    // Diagnostics are separate: any 1996+ OBD-II car can be diagnosed.
    // Everything else — 2020+ cars and brands like Honda, Nissan,
    // Hyundai/Kia, Mercedes and Tesla — is "check by VIN, may need a
    // locksmith/dealer", never a promise. No coverage is claimed here
    // that the app does not actually have.

    private var keyCoverageCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Which cars can it program a key for?")
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Diagnostics work on any 1996+ car (OBD-II). OBD key programming is listed for GM, Ford, Stellantis (Chrysler / Dodge / Ram / Jeep), Toyota / Lexus, VW / Audi, and BMW / Mini, but it is unvalidated — Cosmic has no proven routine for any car yet, so it refuses to send one. Where your car can teach a key itself, use \"Add a Key Yourself\" above.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text("Mazda OBD programming is partial/unvalidated (the onboard add-key guide may still work). Honda needs a credentialed locksmith (Cosmic identifies your key type below), and Mercedes keys use specialist infrared hardware. 2020+ cars are blocked — a locksmith or dealer can program those.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text("\(KeyCoveragePolicy.pricePerKeyText). If your make isn't supported, Cosmic refuses before any charge — no payment, no credit used. Billing isn't connected in the app yet, so nothing can be charged right now.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - This car's key coverage (gate verdict)
    //
    // The KeyCoveragePolicy verdict for the connected/scanned car.
    // NotSupported is a refusal before any charge; Partial warns;
    // Supported is stated without a green "ready" promise — mostly
    // pre-2018 and never guaranteed. No enrollment/payment flow
    // exists on iOS yet; this card is the honest gate it will use.

    private var vehicleCoverage: KeyCoverage {
        let info = obdManager.session.vehicleInfo
        return KeyCoveragePolicy.coverage(make: info.make, vin: info.vin,
                                          modelYear: info.year > 0 ? info.year : nil)
    }

    private var hasIdentifiedVehicle: Bool {
        let info = obdManager.session.vehicleInfo
        return !info.make.isEmpty || info.vin.count >= 3
    }

    private var vehicleCoverageCard: some View {
        Group {
            if hasIdentifiedVehicle {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 8) {
                        Image(systemName: coverageIcon)
                            .foregroundColor(coverageColor)
                        Text(coverageTitle)
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(AppTheme.textPrimary)
                    }
                    Text(coverageBody)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                    if !securityWaitText.isEmpty {
                        Text(securityWaitText)
                            .font(.system(size: 13))
                            .foregroundColor(AppTheme.textDim)
                    }
                }
                .padding()
                .cosmicCard()
                .padding(.horizontal)
            }
        }
    }

    private var securityWaitText: String {
        KeyCoveragePolicy.securityWaitExplanation(
            make: obdManager.session.vehicleInfo.make,
            vin: obdManager.session.vehicleInfo.vin
        )
    }

    private var coverageTitle: String {
        switch vehicleCoverage {
        case .validated: return "Key programming is validated for this car"
        case .listedUnvalidated: return "Listed, but unvalidated — Cosmic won't program this key yet"
        case .partial: return "Key programming isn't ready for this car yet"
        case .notSupported: return "Cosmic can't program a key for this car"
        }
    }

    private var coverageBody: String { vehicleCoverage.message }

    private var coverageIcon: String {
        switch vehicleCoverage {
        case .validated: return "checkmark.seal.fill"
        case .listedUnvalidated, .partial: return "exclamationmark.triangle.fill"
        case .notSupported: return "xmark.octagon.fill"
        }
    }

    // Green only for a genuinely validated profile (none yet).
    private var coverageColor: Color {
        switch vehicleCoverage {
        case .validated: return AppTheme.statusGood
        case .listedUnvalidated, .partial: return AppTheme.statusWarning
        case .notSupported: return AppTheme.statusCritical
        }
    }

// MARK: - Your Honda key (identification + guidance)
    //
    // Cosmic cannot program Honda keys yet: Honda's immobilizer
    // algorithm is not publicly documented and Honda codes require
    // NASTF Security Professional registration. What it can do is
    // identify the key system and prepare the owner for a
    // credentialed locksmith. Mirrors Android HondaKeyGuide.

    private var isHonda: Bool {
        let info = obdManager.session.vehicleInfo
        let make = info.make.lowercased()
        if make.contains("honda") || make.contains("acura") { return true }
        let wmi = String(info.vin.prefix(3)).uppercased()
        return ["1HG", "2HG", "3HG", "JHM", "SHH", "19X", "5J6", "5FN", "2HK", "19U"].contains(wmi)
    }

    private var hondaModelYear: Int? {
        let info = obdManager.session.vehicleInfo
        if info.year > 0 { return info.year }
        return VinValidator.modelYear(vin: info.vin)
    }

    private var hondaChipEra: String {
        guard let year = hondaModelYear else {
            return "Scan the VIN so Cosmic can read the model year."
        }
        switch year {
        case ...2002:
            return "Early Honda immobilizer (ID13-era, red learning key on many models)."
        case 2003...2006:
            return "Honda Immobilizer Type 3: ID13 \u{201C}F\u{201D} chip, HO01/HON66 blank on Civic. No red learning key."
        case 2007...2013:
            return "ID46 transponder era (smart key on some Acura trims from ~2009)."
        case 2014...2017:
            return "G-chip (ID47) turn-key on base trims, smart key on higher trims \u{2014} check which yours has."
        default:
            return "Smart key on most trims; newer cars use server-authenticated programming."
        }
    }

    private var hondaKeyCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Your Honda key")
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text(hondaChipEra)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text("Match the blank to the chip era and blade type (V vs G stamp on the blade). A wrong-chip blank can be cut but will never start the car.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text("Adding a spare while you still have a working key is the cheap, easy case for a locksmith \u{2014} do it before you lose the last key.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text("All keys lost is the expensive case: existing keys are bumped out and every key you keep must be present and re-registered. Bring ID and proof of ownership; a credentialed locksmith will ask.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textDim)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Key Code Card

    private var keyCodeCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Key Code / PIN")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Spacer()
                Image(systemName: "lock.fill")
                    .foregroundColor(AppTheme.textDim)
                    .font(.system(size: 14))
            }

            if !vm.keyCodeResult.message.isEmpty {
                Text(vm.keyCodeResult.message)
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
            } else {
                Text("Cosmic does not extract PINs or key codes. Without a validated profile for your exact car it refuses — no guessed reads, no VIN-to-PIN lookup. A credentialed locksmith or dealer can retrieve codes through their own channels.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
            }

            CosmicButton(
                title: "Check if Cosmic can read it",
                icon: "key.fill",
                style: .secondary,
                isLoading: vm.isReadingKeyCode
            ) {
                Task { await vm.readKeyCode() }
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Add a Key Yourself (onboard procedures)

    private var addKeyYourselfCard: some View {
        NavigationLink(destination: AddKeyYourselfView()) {
            HStack(spacing: 12) {
                Image(systemName: "key.fill")
                    .foregroundColor(AppTheme.neonBlue)
                    .font(.system(size: 18))
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Add a Key Yourself")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text("Some cars teach a new key themselves. Big-picture steps for GM, Ford, Chrysler/Dodge/Jeep/Ram and Mazda — and an honest answer for the rest.")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textSecondary)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .foregroundColor(AppTheme.textDim)
                    .font(.system(size: 13, weight: .semibold))
            }
            .padding()
            .cosmicCard()
        }
        .buttonStyle(.plain)
        .padding(.horizontal)
    }

    // MARK: - Adapter capability tier
    //
    // Honest hardware class: ELM327 clone (diagnostics), STN /
    // OBDLink (key-writing class), J2534 (no Cosmic driver yet).
    // Hardware alone never unlocks key writing — a validated
    // profile for the car is also required, and none exists yet.

    private var adapterCard: some View {
        let capability = obdManager.session.adapterCapability
        let connected = obdManager.connectionState.isConnected && !obdManager.isDemoMode
        return VStack(alignment: .leading, spacing: 8) {
            Text("Your adapter")
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            if connected {
                Text("\(capability.adapterName) — \(capability.hardwareClass.label)")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
                Text("Tier: \(capability.tier.rawValue) · \(capability.compatibility.label)")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
                if !capability.compatibilityNote.isEmpty {
                    Text(capability.compatibilityNote)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
            } else {
                Text("No adapter connected, so its tier is unknown — Cosmic never assumes an adapter is Full. Full adapters: \(AdapterCompatibilityCatalog.fullAdapters.joined(separator: ", ")).")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
            }
            Text("Even a Full STN/OBDLink adapter does not unlock key writing by itself: Cosmic also needs a validated profile for your exact car, and it has none yet. J2534 pass-thru boxes have no Cosmic driver yet.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textDim)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Blank-key guidance for this car

    private var blankKeyCard: some View {
        let oem = VehicleOem.detect(make: obdManager.session.vehicleInfo.make,
                                    vin: obdManager.session.vehicleInfo.vin)
        let guidance = BlankKeyGuide.guidance(oem: oem)
        return VStack(alignment: .leading, spacing: 8) {
            Text("Getting the right blank key")
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text(guidance.headline)
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppTheme.textSecondary)
            Text(guidance.chipNote)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text(guidance.bladeNote)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text(guidance.smartFobNote)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Helpers

    private func securityStatusItem(_ label: String, value: String, color: Color) -> some View {
        VStack(spacing: 3) {
            Text(label)
                .font(.system(size: 10))
                .foregroundColor(AppTheme.textDim)
                .textCase(.uppercase)
            Text(value)
                .font(.system(size: 11, weight: .semibold))
                .foregroundColor(color)
                .multilineTextAlignment(.center)
                .lineLimit(2)
        }
        .frame(maxWidth: .infinity)
    }

    private func statusRow(_ label: String, value: String, icon: String, color: Color) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .foregroundColor(color)
                .font(.system(size: 16))
                .frame(width: 24)
            Text(label)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Spacer()
            Text(value)
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(color)
        }
    }

    private var immobilizerColor: Color {
        switch vm.securityStatus.immobilizerState {
        case .active:       return AppTheme.statusCritical
        case .inactive:     return AppTheme.statusGood
        case .unknown:      return AppTheme.statusUnknown
        case .notSupported: return AppTheme.textDim
        }
    }

    private var keyAuthColor: Color {
        switch vm.securityStatus.keyRecognition {
        case .recognized:    return AppTheme.statusGood
        case .notRecognized: return AppTheme.statusCritical
        case .learningMode:  return AppTheme.statusWarning
        case .unknown:       return AppTheme.statusUnknown
        }
    }

    private var startAuthColor: Color {
        switch vm.securityStatus.startAuthorization {
        case .allowed:   return AppTheme.statusGood
        case .inhibited: return AppTheme.statusCritical
        case .unknown:   return AppTheme.statusUnknown
        }
    }
}
