import SwiftUI
import UIKit
import WebKit

/// One service's own website. The app never reads, changes or fills in the page.
@MainActor
final class Page: NSObject, ObservableObject {
    let service: Int
    let web: WKWebView
    @Published var host = ""
    @Published var progress = 0.0
    @Published var failed = false
    var notice: (String) -> Void = { _ in }
    private var trip: URL?
    private var watching: [NSKeyValueObservation] = []

    init(service: Int) {
        self.service = service
        let c = WKWebViewConfiguration()
        c.allowsInlineMediaPlayback = true
        web = WKWebView(frame: .zero, configuration: c)
        super.init()
        web.navigationDelegate = self
        web.uiDelegate = self
        web.allowsBackForwardNavigationGestures = true
        web.overrideUserInterfaceStyle = .light
        watching = [
            web.observe(\.estimatedProgress) { [weak self] w, _ in MainActor.assumeIsolated { self?.progress = w.estimatedProgress } },
            web.observe(\.url) { [weak self] w, _ in MainActor.assumeIsolated { self?.host = w.url?.host ?? "" } }
        ]
    }

    func open(_ url: URL) { trip = url; failed = false; web.load(URLRequest(url: url)) }
    func reload() { failed = false; if web.url == nil, let trip { web.load(URLRequest(url: trip)) } else { web.reload() } }
    func clear() { trip = nil; web.load(URLRequest(url: URL(string: "about:blank")!)) }

    private func fail(_ error: Error) {
        let e = error as NSError
        // A page that replaced itself, or that we stopped, is not a failure.
        if e.code == NSURLErrorCancelled || e.domain == "WebKitErrorDomain" { return }
        failed = true
    }
}

extension Page: WKNavigationDelegate {
    func webView(_ w: WKWebView, decidePolicyFor action: WKNavigationAction, decisionHandler: @escaping @MainActor @Sendable (WKNavigationActionPolicy) -> Void) {
        let url = action.request.url, main = action.targetFrame?.isMainFrame ?? true
        switch Links.route(url) {
        case .stay:
            // iOS may hand a tapped link to the Uber or Ola app when it leads to another address. Opening it ourselves keeps it in here.
            if main, action.targetFrame != nil, action.navigationType == .linkActivated, let url, url.host != w.url?.host {
                decisionHandler(.cancel); w.load(action.request)
            } else { decisionHandler(.allow) }
        case .outside:
            decisionHandler(.cancel); if main, let url { UIApplication.shared.open(url) }
        case .block:
            decisionHandler(.cancel); if action.navigationType == .linkActivated { notice("That opens another app. Stay here and use the web page.") }
        }
    }
    func webView(_ w: WKWebView, didStartProvisionalNavigation n: WKNavigation!) { failed = false }
    func webView(_ w: WKWebView, didFailProvisionalNavigation n: WKNavigation!, withError error: Error) { fail(error) }
    func webView(_ w: WKWebView, didFail n: WKNavigation!, withError error: Error) { fail(error) }
    func webViewWebContentProcessDidTerminate(_ w: WKWebView) { w.reload() }
}

extension Page: WKUIDelegate {
    /// Links that ask for a new window open here instead.
    func webView(_ w: WKWebView, createWebViewWith c: WKWebViewConfiguration, for action: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if Links.route(action.request.url) == .stay { w.load(action.request) }
        return nil
    }
    // Without these two, a page's own question, such as "Cancel this ride?", would never appear.
    func webView(_ w: WKWebView, runJavaScriptAlertPanelWithMessage message: String, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping @MainActor @Sendable () -> Void) {
        ask(message, no: nil) { _ in completionHandler() }
    }
    func webView(_ w: WKWebView, runJavaScriptConfirmPanelWithMessage message: String, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping @MainActor @Sendable (Bool) -> Void) {
        ask(message, no: "Cancel") { completionHandler($0) }
    }
    private func ask(_ message: String, no: String?, then: @escaping @MainActor (Bool) -> Void) {
        guard var top = web.window?.rootViewController else { then(false); return }
        while let next = top.presentedViewController { top = next }
        let a = UIAlertController(title: host, message: message, preferredStyle: .alert)
        if let no { a.addAction(UIAlertAction(title: no, style: .cancel) { _ in then(false) }) }
        a.addAction(UIAlertAction(title: "OK", style: .default) { _ in then(true) })
        top.present(a, animated: true)
    }
}

struct WebPage: UIViewRepresentable {
    let page: Page
    func makeUIView(context: Context) -> WKWebView { page.web }
    func updateUIView(_ view: WKWebView, context: Context) {}
}
