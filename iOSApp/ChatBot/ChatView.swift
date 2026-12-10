import SwiftUI

// MARK: - Colors (same palette as Android, light + dark)
extension Color {
    static func dyn(_ light: UInt, _ dark: UInt) -> Color {
        Color(UIColor { $0.userInterfaceStyle == .dark ? UIColor(hex: dark) : UIColor(hex: light) })
    }
    static let accent      = dyn(0x0F9D7A, 0x3CC79F)
    static let onAccent    = dyn(0xFFFFFF, 0x00281D)
    static let bg          = dyn(0xF6F5F2, 0x121312)
    static let surface     = dyn(0xFFFFFF, 0x1B1D1C)
    static let surfaceVar  = dyn(0xECEAE5, 0x262928)
    static let ink         = dyn(0x1C1B19, 0xE8E7E3)
    static let inkSoft     = dyn(0x6B6862, 0x9C9A94)
    static let line        = dyn(0xDDDAD3, 0x34373A)
}
extension UIColor {
    convenience init(hex: UInt) {
        self.init(red: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255,
                  blue: CGFloat(hex & 0xFF) / 255, alpha: 1)
    }
}

private let suggestions = [
    "Explain black holes simply",
    "Write a short poem about rain",
    "Give me 3 dinner ideas",
    "How do I learn Swift fast?"
]

// MARK: - Main screen
struct ChatView: View {
    @State private var messages: [Msg] = []
    @State private var input = ""
    @State private var loading = false

    var body: some View {
        VStack(spacing: 0) {
            TopBar(loading: loading, canReset: !messages.isEmpty && !loading) {
                withAnimation(.spring(duration: 0.4)) { messages.removeAll() }
            }

            ZStack {
                if messages.isEmpty {
                    EmptyState { send($0) }
                        .transition(.opacity)
                } else {
                    ScrollViewReader { proxy in
                        ScrollView {
                            LazyVStack(spacing: 10) {
                                ForEach(messages) { m in
                                    MessageBubble(msg: m).id(m.id)
                                }
                                if loading { TypingBubble().id("typing") }
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 12)
                        }
                        .scrollDismissesKeyboard(.interactively)
                        .onChange(of: messages.count) { scrollDown(proxy) }
                        .onChange(of: loading) { scrollDown(proxy) }
                    }
                    .transition(.opacity)
                }
            }
            .frame(maxHeight: .infinity)
            .animation(.easeInOut(duration: 0.4), value: messages.isEmpty)

            InputBar(text: $input, enabled: !loading) { send(input) }
        }
        .background(Color.bg.ignoresSafeArea())
    }

    private func scrollDown(_ proxy: ScrollViewProxy) {
        withAnimation(.easeOut(duration: 0.3)) {
            if loading { proxy.scrollTo("typing", anchor: .bottom) }
            else if let last = messages.last { proxy.scrollTo(last.id, anchor: .bottom) }
        }
    }

    private func send(_ text: String) {
        let q = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty, !loading else { return }
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
        messages.append(Msg(role: "user", text: q))
        input = ""
        loading = true
        Task {
            let reply = await ChatService.ask(messages)
            messages.append(Msg(role: "assistant", text: reply))
            loading = false
        }
    }
}

// MARK: - Top bar
struct TopBar: View {
    let loading: Bool
    let canReset: Bool
    let onNewChat: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 12) {
                Avatar(size: 40, pulsing: loading)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Chat Assistant").font(.system(size: 18, weight: .semibold)).foregroundStyle(Color.ink)
                    HStack(spacing: 6) {
                        Circle().fill(loading ? Color.orange : Color.accent).frame(width: 7, height: 7)
                        Text(loading ? "Typing…" : "Online").font(.system(size: 13)).foregroundStyle(Color.inkSoft)
                    }
                    .id(loading)
                    .transition(.asymmetric(insertion: .move(edge: .bottom).combined(with: .opacity),
                                            removal: .move(edge: .top).combined(with: .opacity)))
                }
                .animation(.spring(duration: 0.35), value: loading)
                Spacer()
                if canReset {
                    Button(action: onNewChat) {
                        Image(systemName: "plus")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundStyle(Color.accent)
                            .frame(width: 40, height: 40)
                            .background(Circle().fill(Color.surfaceVar))
                    }
                    .transition(.scale.combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.4, dampingFraction: 0.5), value: canReset)
            .padding(.horizontal, 16).padding(.vertical, 12)
            Divider().overlay(Color.line)
        }
    }
}

// MARK: - Avatar
struct Avatar: View {
    let size: CGFloat
    var pulsing = false
    @State private var pulse = false

    var body: some View {
        Text("AI")
            .font(.system(size: size * 0.36, weight: .bold))
            .foregroundStyle(Color.onAccent)
            .frame(width: size, height: size)
            .background(Circle().fill(Color.accent))
            .scaleEffect(pulsing && pulse ? 1.12 : 1)
            .animation(pulsing ? .easeInOut(duration: 0.7).repeatForever(autoreverses: true) : .default, value: pulse)
            .onAppear { pulse = true }
    }
}

// MARK: - Empty state
struct EmptyState: View {
    let onPick: (String) -> Void
    @State private var shown = false
    @State private var float = false

    var body: some View {
        VStack(spacing: 0) {
            Avatar(size: 72)
                .offset(y: float ? -6 : 6)
                .animation(.easeInOut(duration: 2).repeatForever(autoreverses: true), value: float)
                .scaleEffect(shown ? 1 : 0.3)
                .opacity(shown ? 1 : 0)
                .animation(.spring(response: 0.5, dampingFraction: 0.45), value: shown)

            VStack(spacing: 6) {
                Text("How can I help today?").font(.system(size: 24, weight: .semibold)).foregroundStyle(Color.ink)
                Text("Ask anything, or try one of these:").font(.system(size: 15)).foregroundStyle(Color.inkSoft)
            }
            .padding(.top, 20)
            .opacity(shown ? 1 : 0)
            .offset(y: shown ? 0 : 20)
            .animation(.easeOut(duration: 0.5).delay(0.15), value: shown)

            VStack(spacing: 10) {
                ForEach(Array(suggestions.enumerated()), id: \.offset) { i, s in
                    Button { onPick(s) } label: {
                        Text(s)
                            .font(.system(size: 15))
                            .foregroundStyle(Color.ink)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 16).padding(.vertical, 14)
                            .background(RoundedRectangle(cornerRadius: 14).fill(Color.surface))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.line, lineWidth: 1))
                    }
                    .buttonStyle(PressStyle())
                    .opacity(shown ? 1 : 0)
                    .offset(y: shown ? 0 : 30)
                    .animation(.easeOut(duration: 0.4).delay(0.3 + Double(i) * 0.09), value: shown)
                }
            }
            .padding(.top, 24)
        }
        .padding(24)
        .onAppear { shown = true; float = true }
    }
}

struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.spring(duration: 0.2), value: configuration.isPressed)
    }
}

// MARK: - Message bubble
struct MessageBubble: View {
    let msg: Msg
    @State private var appeared = false
    @State private var visibleChars = 0

    private var mine: Bool { msg.role == "user" }

    var body: some View {
        HStack(alignment: .bottom, spacing: 8) {
            if mine { Spacer(minLength: 50) } else { Avatar(size: 28) }

            Text(mine ? msg.text : String(msg.text.prefix(visibleChars)))
                .font(.system(size: 15))
                .lineSpacing(4)
                .foregroundStyle(mine ? Color.onAccent : msg.isError ? Color(red: 0.61, green: 0.17, blue: 0.13) : Color.ink)
                .padding(.horizontal, 15).padding(.vertical, 11)
                .background(
                    UnevenRoundedRectangle(
                        topLeadingRadius: 20, bottomLeadingRadius: mine ? 20 : 6,
                        bottomTrailingRadius: mine ? 6 : 20, topTrailingRadius: 20
                    )
                    .fill(mine ? Color.accent : msg.isError ? Color(red: 0.99, green: 0.89, blue: 0.89) : Color.surface)
                )
                .overlay(
                    UnevenRoundedRectangle(
                        topLeadingRadius: 20, bottomLeadingRadius: mine ? 20 : 6,
                        bottomTrailingRadius: mine ? 6 : 20, topTrailingRadius: 20
                    )
                    .stroke(mine ? Color.clear : Color.line, lineWidth: 1)
                )
                .contextMenu {
                    Button { UIPasteboard.general.string = msg.text } label: { Label("Copy", systemImage: "doc.on.doc") }
                }

            if !mine { Spacer(minLength: 50) }
        }
        .opacity(appeared ? 1 : 0)
        .scaleEffect(appeared ? 1 : 0.9, anchor: mine ? .bottomTrailing : .bottomLeading)
        .offset(x: appeared ? 0 : (mine ? 30 : -30), y: appeared ? 0 : 20)
        .onAppear {
            withAnimation(.spring(response: 0.45, dampingFraction: 0.7)) { appeared = true }
            if !mine { typeOut() }
        }
    }

    private func typeOut() {
        let total = msg.text.count
        let step = max(1, total / 120)
        Task { @MainActor in
            while visibleChars < total {
                visibleChars = min(total, visibleChars + step)
                try? await Task.sleep(nanoseconds: 12_000_000)
            }
        }
    }
}

// MARK: - Typing indicator
struct TypingBubble: View {
    @State private var bounce = false

    var body: some View {
        HStack(alignment: .bottom, spacing: 8) {
            Avatar(size: 28, pulsing: true)
            HStack(spacing: 6) {
                ForEach(0..<3) { i in
                    Circle()
                        .fill(Color.inkSoft)
                        .frame(width: 8, height: 8)
                        .offset(y: bounce ? -5 : 3)
                        .opacity(bounce ? 1 : 0.4)
                        .animation(.easeInOut(duration: 0.45).repeatForever().delay(Double(i) * 0.15), value: bounce)
                }
            }
            .padding(.horizontal, 18).padding(.vertical, 16)
            .background(UnevenRoundedRectangle(topLeadingRadius: 20, bottomLeadingRadius: 6,
                                               bottomTrailingRadius: 20, topTrailingRadius: 20).fill(Color.surface))
            .overlay(UnevenRoundedRectangle(topLeadingRadius: 20, bottomLeadingRadius: 6,
                                            bottomTrailingRadius: 20, topTrailingRadius: 20).stroke(Color.line))
            Spacer()
        }
        .transition(.opacity.combined(with: .move(edge: .bottom)))
        .onAppear { bounce = true }
    }
}

// MARK: - Input bar
struct InputBar: View {
    @Binding var text: String
    let enabled: Bool
    let onSend: () -> Void

    private var canSend: Bool { enabled && !text.trimmingCharacters(in: .whitespaces).isEmpty }

    var body: some View {
        HStack(alignment: .bottom, spacing: 8) {
            TextField("Message…", text: $text, axis: .vertical)
                .lineLimit(1...5)
                .font(.system(size: 16))
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 18).padding(.vertical, 14)
                .background(RoundedRectangle(cornerRadius: 24).fill(Color.surface))
                .overlay(RoundedRectangle(cornerRadius: 24).stroke(Color.line, lineWidth: 1))
                .submitLabel(.send)
                .onSubmit { if canSend { onSend() } }

            Button(action: onSend) {
                Image(systemName: "paperplane.fill")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(canSend ? Color.onAccent : Color.inkSoft)
                    .rotationEffect(.degrees(canSend ? 45 : 15))
                    .frame(width: 52, height: 52)
                    .background(Circle().fill(canSend ? Color.accent : Color.surfaceVar))
                    .scaleEffect(canSend ? 1 : 0.85)
            }
            .disabled(!canSend)
            .animation(.spring(response: 0.35, dampingFraction: 0.5), value: canSend)
        }
        .padding(.horizontal, 12).padding(.vertical, 10)
    }
}

#Preview { ChatView() }
