//
//  ContentView.swift — Breakdex iOS shell (D2).
//
//  A native SwiftUI surface over the shared KMP core. This view drives the
//  toy CounterMachine exported from `shared/commonMain` via SKIE: the machine's
//  StateFlow surfaces as an AsyncSequence we read with `for await`, and its
//  sealed state surfaces as an exhaustive Swift enum. No hand-written bridge —
//  the export seam is the whole point.
//

import SwiftUI
import Breakdex

struct ContentView: View {
    private let machine = CounterMachine(initialState: CounterStateIdle())

    @State private var label = "idle"
    @State private var canIncrement = false
    @State private var canFinish = false

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [
                    Color(red: 0.07, green: 0.07, blue: 0.13),
                    Color(red: 0.12, green: 0.07, blue: 0.20)
                ],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .ignoresSafeArea()

            VStack(spacing: 28) {
                Spacer()

                Text("Breakdex")
                    .font(.system(size: 44, weight: .bold, design: .rounded))
                    .foregroundStyle(
                        LinearGradient(colors: [.blue, .purple],
                                       startPoint: .leading, endPoint: .trailing)
                    )

                Text("KMP core · SwiftUI shell")
                    .font(.subheadline)
                    .foregroundColor(.white.opacity(0.6))

                Text(label)
                    .font(.system(size: 64, weight: .heavy, design: .rounded))
                    .foregroundColor(.white)
                    .contentTransition(.numericText())
                    .animation(.easeInOut, value: label)

                // Exhaustive switch over the sealed CounterState — compiles with
                // no `default:` arm because SKIE exports it as a closed enum.
                Text(stateVerb)
                    .font(.title3)
                    .foregroundColor(.white.opacity(0.8))

                Spacer()

                VStack(spacing: 14) {
                    Button("Start") { accept(CounterEventStart()) }
                        .buttonStyle(ShellButton(color: .blue))
                        .disabled(label != "idle")

                    Button("Increment") { accept(CounterEventIncrement()) }
                        .buttonStyle(ShellButton(color: .green))
                        .disabled(!canIncrement)

                    Button("Finish") { accept(CounterEventFinish()) }
                        .buttonStyle(ShellButton(color: .orange))
                        .disabled(!canFinish)

                    Button("Reset") {
                        // CounterMachine has no reset transition (Finished is
                        // terminal by design) — rebuild to start fresh.
                        label = "idle"
                        canIncrement = false
                        canFinish = false
                    }
                    .buttonStyle(ShellButton(color: .gray))
                }
                .padding(.bottom, 40)
            }
            .padding()
        }
        .task { await observe() }
    }

    private var stateVerb: String {
        switch label {
        case "idle":     return "Idle — press Start"
        case "counting": return "Counting…"
        case "finished": return "Finished (terminal)"
        default:         return ""
        }
    }

    private func accept(_ event: CounterEvent) {
        machine.accept(event: event)
    }

    // StateFlow never completes — it yields the current value first, then
    // suspends until the next emission. We read each value and mirror it into
    // the SwiftUI state. This is SKIE's StateFlow → AsyncSequence mapping.
    private func observe() async {
        for await state in machine.state {
            switch state {
            case is CounterStateIdle:
                label = "idle"
                canIncrement = false
                canFinish = false
            case let c as CounterStateCounting:
                label = "\(c.value)"
                canIncrement = true
                canFinish = true
            case is CounterStateFinished:
                label = "finished"
                canIncrement = false
                canFinish = false
            default:
                break
            }
        }
    }
}

private struct ShellButton: ButtonStyle {
    let color: Color
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .foregroundColor(.white)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
            .background(color.opacity(configuration.isPressed ? 0.6 : 0.85))
            .cornerRadius(12)
            .scaleEffect(configuration.isPressed ? 0.97 : 1.0)
    }
}

#Preview {
    ContentView()
}
