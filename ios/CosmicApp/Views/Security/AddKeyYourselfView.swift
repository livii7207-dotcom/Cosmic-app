import SwiftUI

// MARK: - Add a Key Yourself (picture-book Simple Key Guide)
//
// Giant picture + one sentence + manual Next. Timers only count
// waits; they never auto-advance. Only manufacturer-published
// onboard procedures are offered (GM / Ford / Chrysler / Mazda);
// Toyota/Nissan/Hyundai-Kia/Honda and others get honest locksmith
// wording instead of an invented sequence. The did-it-start
// answer is recorded on this phone only, never uploaded.

struct AddKeyYourselfView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager

    /// nil = use the connected/scanned car; set when picked manually.
    @State private var pickedOem: VehicleOem?
    @State private var showMakePicker = false
    @State private var activeProcedure: OnboardKeyProcedure?

    private var vehicleInfo: VehicleInfo { obdManager.session.vehicleInfo }

    private var detectedOem: VehicleOem {
        VehicleOem.detect(make: vehicleInfo.make, vin: vehicleInfo.vin)
    }

    private var oem: VehicleOem { pickedOem ?? detectedOem }

    var body: some View {
        ZStack {
            AppTheme.backgroundDark.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("Some cars can teach a new key themselves — no adapter, no app programming. Cosmic just walks you through the steps from the owner's manual.")
                        .font(.system(size: 14))
                        .foregroundColor(AppTheme.textSecondary)

                    switch SimpleKeyGuide.guide(for: oem) {
                    case .pictures(let vehicleName, let procedures):
                        Text("For \(vehicleName)")
                            .font(.system(size: 18, weight: .bold))
                            .foregroundColor(AppTheme.textPrimary)
                        ForEach(procedures) { procedure in
                            procedureCard(procedure)
                        }
                    case .needsLocksmith(let vehicleName, let why):
                        locksmithCard(vehicleName: vehicleName, why: why)
                    }

                    blankKeyCard

                    Button {
                        showMakePicker = true
                    } label: {
                        Text(pickedOem == nil ? "Not this car? Pick my make" : "Pick a different make")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(AppTheme.neonBlue)
                    }

                    Text("Always confirm against the owner's manual for your exact year and model — manufacturers change these procedures between model years. Only add keys to a car you own or are allowed to work on.")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textDim)
                }
                .padding()
            }
        }
        .navigationTitle("Add a Key Yourself")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showMakePicker) {
            NavigationStack {
                List(VehicleOem.allCases.filter { $0 != .generic }, id: \.self) { make in
                    Button(make.shortName) {
                        pickedOem = make
                        showMakePicker = false
                    }
                    .foregroundColor(AppTheme.textPrimary)
                }
                .navigationTitle("Pick your make")
                .navigationBarTitleDisplayMode(.inline)
            }
        }
        .sheet(item: $activeProcedure) { procedure in
            NavigationStack {
                OnboardKeyGuideView(procedure: procedure, vin: vehicleInfo.vin)
            }
        }
    }

    private func procedureCard(_ procedure: OnboardKeyProcedure) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(procedure.title)
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text(procedure.summary)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text("You need: \(procedure.requires)")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            CosmicButton(title: "Start — step by step", icon: "key.fill", style: .primary) {
                activeProcedure = procedure
            }
        }
        .padding()
        .cosmicCard()
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func locksmithCard(vehicleName: String, why: String) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                Image(systemName: "person.badge.key.fill")
                    .foregroundColor(AppTheme.statusWarning)
                Text("For \(vehicleName), this needs a locksmith")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
            }
            Text(why)
                .font(.system(size: 14))
                .foregroundColor(AppTheme.textSecondary)
            Text("Adding a spare while you still have a working key is the cheap, easy case — do it before you lose the last key. Bring ID and proof of ownership; a credentialed locksmith will ask.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textDim)
        }
        .padding()
        .cosmicCard()
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var blankKeyCard: some View {
        let guidance = BlankKeyGuide.guidance(oem: oem)
        return VStack(alignment: .leading, spacing: 8) {
            Text("Getting the right blank key")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text(guidance.headline)
                .font(.system(size: 14, weight: .semibold))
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
            Text("A wrong-chip blank can be cut perfectly and still never start the car. Match the stamp on your working key.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textDim)
        }
        .padding()
        .cosmicCard()
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

// MARK: - Guided steps (prep -> picture steps -> did it start?)

struct OnboardKeyGuideView: View {
    let procedure: OnboardKeyProcedure
    let vin: String

    @Environment(\.dismiss) private var dismiss
    /// -1 = prep, 0..<steps.count = step, steps.count = outcome.
    @State private var stage = -1
    @State private var started: Bool?

    var body: some View {
        ZStack {
            AppTheme.backgroundDark.ignoresSafeArea()
            ScrollView {
                VStack(spacing: 20) {
                    if stage < 0 {
                        prepView
                    } else if stage < procedure.steps.count {
                        stepView(procedure.steps[stage], index: stage)
                    } else {
                        outcomeView
                    }
                }
                .padding()
            }
        }
        .navigationTitle(procedure.title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarLeading) {
                Button("Close") { dismiss() }.foregroundColor(AppTheme.neonBlue)
            }
        }
    }

    private var prepView: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(procedure.make)
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppTheme.textDim)
                .textCase(.uppercase)
            Text(procedure.summary)
                .font(.system(size: 16))
                .foregroundColor(AppTheme.textPrimary)
            prepRow(title: "Applies to", text: procedure.appliesTo)
            prepRow(title: "You need", text: procedure.requires)
            ForEach(procedure.warnings, id: \.self) { warning in
                HStack(alignment: .top, spacing: 8) {
                    Image(systemName: "exclamationmark.triangle.fill")
                        .foregroundColor(AppTheme.statusWarning)
                        .font(.system(size: 13))
                    Text(warning)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
            }
            CosmicButton(title: "I'm ready — first step", icon: "arrow.right", style: .primary) {
                stage = 0
            }
            .frame(maxWidth: .infinity)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func prepRow(title: String, text: String) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(.system(size: 12, weight: .semibold))
                .foregroundColor(AppTheme.textDim)
                .textCase(.uppercase)
            Text(text)
                .font(.system(size: 14))
                .foregroundColor(AppTheme.textSecondary)
        }
    }

    private func stepView(_ step: OnboardKeyStep, index: Int) -> some View {
        VStack(spacing: 20) {
            Text("Step \(index + 1) of \(procedure.steps.count)")
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppTheme.textDim)

            // Giant picture.
            Image(systemName: SimpleKeyGuide.symbol(for: step))
                .font(.system(size: 110))
                .foregroundColor(AppTheme.neonBlue)
                .frame(height: 150)

            Text(step.title)
                .font(.system(size: 26, weight: .bold))
                .foregroundColor(AppTheme.textPrimary)
                .multilineTextAlignment(.center)

            // One sentence (the step detail).
            Text(step.detail)
                .font(.system(size: 18))
                .foregroundColor(AppTheme.textSecondary)
                .multilineTextAlignment(.center)

            if let window = step.windowNote {
                HStack(spacing: 6) {
                    Image(systemName: "clock.fill")
                    Text(window)
                        .font(.system(size: 14, weight: .semibold))
                }
                .foregroundColor(AppTheme.statusWarning)
            }

            if let timer = step.timerSeconds {
                StepWaitTimer(totalSeconds: timer)
                    .id("\(procedure.id)-\(index)")
            }

            // Manual Next only — timers never auto-advance.
            CosmicButton(
                title: index == procedure.steps.count - 1 ? "Done — test the key" : "Done — next",
                icon: "arrow.right",
                style: .primary
            ) {
                stage += 1
            }
            .frame(maxWidth: .infinity)

            if index > 0 {
                Button("Back a step") { stage -= 1 }
                    .font(.system(size: 14))
                    .foregroundColor(AppTheme.textDim)
            }
        }
    }

    private var outcomeView: some View {
        VStack(spacing: 20) {
            Image(systemName: "car.fill")
                .font(.system(size: 90))
                .foregroundColor(AppTheme.neonBlue)
                .frame(height: 130)

            if let started {
                Text(started ? "It started — your new key works." : "It didn't start.")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(AppTheme.textPrimary)
                    .multilineTextAlignment(.center)
                if !started {
                    Text(procedure.ifItFails)
                        .font(.system(size: 15))
                        .foregroundColor(AppTheme.textSecondary)
                        .multilineTextAlignment(.center)
                }
                Text("Saved on this phone only — never uploaded.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
                CosmicButton(title: "Done", icon: "checkmark", style: .primary) {
                    dismiss()
                }
                .frame(maxWidth: .infinity)
            } else {
                Text("Did the car start with the new key?")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(AppTheme.textPrimary)
                    .multilineTextAlignment(.center)
                HStack(spacing: 12) {
                    CosmicButton(title: "Yes, it started", icon: "checkmark", style: .primary) {
                        record(started: true)
                    }
                    CosmicButton(title: "No, it doesn't", icon: "xmark", style: .secondary) {
                        record(started: false)
                    }
                }
            }
        }
    }

    private func record(started: Bool) {
        self.started = started
        SimpleKeyGuide.recordOutcome(procedureId: procedure.id, vin: vin, started: started)
    }
}

/// Countdown for a wait step. Shows time left; finishing never
/// advances the guide — the user taps Next when ready.
private struct StepWaitTimer: View {
    let totalSeconds: Int
    @State private var remaining: Int
    @State private var running = true

    init(totalSeconds: Int) {
        self.totalSeconds = totalSeconds
        _remaining = State(initialValue: totalSeconds)
    }

    var body: some View {
        VStack(spacing: 8) {
            Text(remaining == 0
                 ? "Time's up — check the dash light, then tap Next"
                 : "Wait \(format(remaining))")
                .font(.system(size: 20, weight: .bold, design: .monospaced))
                .foregroundColor(remaining == 0 ? AppTheme.statusGood : AppTheme.textPrimary)
            ProgressView(value: Double(totalSeconds - remaining), total: Double(max(totalSeconds, 1)))
                .tint(AppTheme.neonBlue)
            Button(remaining == 0 ? "Restart timer" : (running ? "Pause timer" : "Resume timer")) {
                if remaining == 0 {
                    remaining = totalSeconds
                    running = true
                } else {
                    running.toggle()
                }
            }
            .font(.system(size: 13, weight: .semibold))
            .foregroundColor(AppTheme.neonBlue)
        }
        .task {
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                if running && remaining > 0 { remaining -= 1 }
            }
        }
    }

    private func format(_ seconds: Int) -> String {
        seconds >= 60
            ? String(format: "%d:%02d", seconds / 60, seconds % 60)
            : "\(seconds)s"
    }
}
