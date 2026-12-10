import Foundation

struct Msg: Identifiable, Equatable {
    let id = UUID()
    let role: String   // "user" or "assistant"
    let text: String
    var isError: Bool { text.hasPrefix("Error") }
}

enum ChatService {
    static func ask(_ history: [Msg]) async -> String {
        var messages: [[String: String]] = [["role": "system", "content": "You are a helpful assistant."]]
        for m in history where !m.isError {
            messages.append(["role": m.role, "content": m.text])
        }
        let body: [String: Any] = ["model": "gpt-4o-mini", "messages": messages]

        var req = URLRequest(url: URL(string: "https://api.openai.com/v1/chat/completions")!)
        req.httpMethod = "POST"
        req.timeoutInterval = 60
        req.setValue("Bearer \(Secrets.openAIKey)", forHTTPHeaderField: "Authorization")
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONSerialization.data(withJSONObject: body)

        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            guard code == 200 else {
                return "Error \(code): \(String(data: data, encoding: .utf8) ?? "")"
            }
            let json = try JSONSerialization.jsonObject(with: data) as? [String: Any]
            let choices = json?["choices"] as? [[String: Any]]
            let message = choices?.first?["message"] as? [String: Any]
            return message?["content"] as? String ?? "Error: empty reply"
        } catch {
            return "Error: \(error.localizedDescription)"
        }
    }
}
