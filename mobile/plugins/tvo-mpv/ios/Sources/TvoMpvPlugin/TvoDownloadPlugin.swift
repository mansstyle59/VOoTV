import Foundation
import Capacitor

/// Téléchargements hors connexion (films et épisodes) sur iPhone.
/// Session « en arrière-plan » d'iOS : le téléchargement continue quand on quitte TVO
/// (pas si on force la fermeture de l'appli). Les fichiers restent dans le dossier privé de TVO,
/// exclus de la sauvegarde iCloud.
@objc(TvoDownloadPlugin)
public class TvoDownloadPlugin: CAPPlugin, CAPBridgedPlugin {
    public let identifier = "TvoDownloadPlugin"
    public let jsName = "TvoDownload"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "start", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "status", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "cancel", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "remove", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "exists", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "fetchSmall", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "storage", returnType: CAPPluginReturnPromise),
    ]

    override public func load() {
        _ = TvoDownloads.shared
    }

    @objc func start(_ call: CAPPluginCall) {
        guard let s = call.getString("url"), let url = URL(string: s) else { call.reject("Adresse manquante"); return }
        let file = TvoDownloads.safe(call.getString("file") ?? "video.mp4")
        var headers: [String: String] = [:]
        if let h = call.getObject("headers") { for (k, v) in h { if let x = v as? String { headers[k] = x } } }
        let wifi = call.getBool("wifiOnly") ?? true
        let nid = TvoDownloads.shared.start(url: url, file: file, headers: headers, wifiOnly: wifi)
        call.resolve(["nid": nid, "path": TvoDownloads.shared.dir.appendingPathComponent(file).path])
    }

    @objc func status(_ call: CAPPluginCall) {
        let ids = (call.getArray("ids") as? [String]) ?? []
        TvoDownloads.shared.status(ids) { items in call.resolve(["items": items]) }
    }

    @objc func cancel(_ call: CAPPluginCall) {
        TvoDownloads.shared.cancel(call.getString("nid") ?? "")
        call.resolve()
    }

    @objc func remove(_ call: CAPPluginCall) {
        var ok = false
        if let p = call.getString("path"), p.hasPrefix(TvoDownloads.shared.dir.path) {
            ok = (try? FileManager.default.removeItem(atPath: p)) != nil
        }
        call.resolve(["ok": ok])
    }

    @objc func exists(_ call: CAPPluginCall) {
        let p = call.getString("path") ?? ""
        let attrs = try? FileManager.default.attributesOfItem(atPath: p)
        call.resolve(["exists": attrs != nil, "size": (attrs?[.size] as? NSNumber)?.int64Value ?? 0])
    }

    @objc func fetchSmall(_ call: CAPPluginCall) {
        guard let s = call.getString("url"), let url = URL(string: s) else { call.reject("Adresse manquante"); return }
        let dest = TvoDownloads.shared.dir.appendingPathComponent(TvoDownloads.safe(call.getString("file") ?? "img.jpg"))
        URLSession.shared.downloadTask(with: url) { tmp, resp, err in
            guard let tmp = tmp, err == nil else { call.reject("Image indisponible"); return }
            try? FileManager.default.removeItem(at: dest)
            do { try FileManager.default.moveItem(at: tmp, to: dest); call.resolve(["path": dest.path]) }
            catch { call.reject("Image indisponible") }
        }.resume()
    }

    @objc func storage(_ call: CAPPluginCall) {
        var o: [String: Any] = [:]
        let d = TvoDownloads.shared.dir
        if let v = try? d.resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey, .volumeTotalCapacityKey]) {
            o["free"] = v.volumeAvailableCapacityForImportantUsage ?? 0
            o["total"] = v.volumeTotalCapacity ?? 0
        }
        var used: Int64 = 0
        if let l = try? FileManager.default.contentsOfDirectory(at: d, includingPropertiesForKeys: [.fileSizeKey]) {
            for f in l { used += Int64((try? f.resourceValues(forKeys: [.fileSizeKey]).fileSize) ?? 0) }
        }
        o["used"] = used
        call.resolve(o)
    }
}

/// Gestion des sessions de téléchargement (une pour le Wi-Fi seul, une pour tous les réseaux).
final class TvoDownloads: NSObject, URLSessionDownloadDelegate {
    static let shared = TvoDownloads()
    let dir: URL
    private var wifiSession: URLSession!
    private var anySession: URLSession!
    private let q = DispatchQueue(label: "app.tvo.dl")
    /// nid -> état (« running », « done », « failed »), octets, total
    private var info: [String: [String: Any]] = [:]
    private let key = "tvo.dl.info"

    static func safe(_ s: String) -> String {
        return String(s.map { $0.isLetter || $0.isNumber || $0 == "." || $0 == "_" || $0 == "-" ? $0 : "_" })
    }

    override init() {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        var d = base.appendingPathComponent("TVO/Downloads", isDirectory: true)
        try? FileManager.default.createDirectory(at: d, withIntermediateDirectories: true)
        var rv = URLResourceValues(); rv.isExcludedFromBackup = true
        try? d.setResourceValues(rv)
        dir = d
        super.init()
        info = (UserDefaults.standard.dictionary(forKey: key) as? [String: [String: Any]]) ?? [:]
        let w = URLSessionConfiguration.background(withIdentifier: "app.tvo.mobile.dl.wifi")
        w.allowsCellularAccess = false
        w.sessionSendsLaunchEvents = true
        w.isDiscretionary = false
        let a = URLSessionConfiguration.background(withIdentifier: "app.tvo.mobile.dl.any")
        a.allowsCellularAccess = true
        a.sessionSendsLaunchEvents = true
        a.isDiscretionary = false
        wifiSession = URLSession(configuration: w, delegate: self, delegateQueue: nil)
        anySession = URLSession(configuration: a, delegate: self, delegateQueue: nil)
    }

    private func save() { UserDefaults.standard.set(info, forKey: key) }

    func start(url: URL, file: String, headers: [String: String], wifiOnly: Bool) -> String {
        var req = URLRequest(url: url)
        for (k, v) in headers { req.setValue(v, forHTTPHeaderField: k) }
        let s = wifiOnly ? wifiSession! : anySession!
        let task = s.downloadTask(with: req)
        let nid = (wifiOnly ? "w" : "a") + String(task.taskIdentifier) + "-" + String(Int(Date().timeIntervalSince1970))
        task.taskDescription = nid + "|" + file
        q.sync { info[nid] = ["state": "waiting", "bytes": 0, "total": -1]; save() }
        task.resume()
        return nid
    }

    func status(_ ids: [String], done: @escaping ([[String: Any]]) -> Void) {
        q.async {
            var out: [[String: Any]] = []
            for id in ids {
                if var o = self.info[id] { o["nid"] = id; out.append(o) }
                else { out.append(["nid": id, "state": "failed", "bytes": 0, "total": -1]) }
            }
            done(out)
        }
    }

    func cancel(_ nid: String) {
        for s in [wifiSession!, anySession!] {
            s.getAllTasks { tasks in
                for t in tasks where (t.taskDescription ?? "").hasPrefix(nid + "|") { t.cancel() }
            }
        }
        q.async { self.info[nid] = nil; self.save() }
    }

    private func parts(_ t: URLSessionTask) -> (String, String)? {
        guard let d = t.taskDescription, let i = d.firstIndex(of: "|") else { return nil }
        return (String(d[..<i]), String(d[d.index(after: i)...]))
    }

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didWriteData bytesWritten: Int64, totalBytesWritten: Int64, totalBytesExpectedToWrite: Int64) {
        guard let pp = parts(downloadTask) else { return }
        let nid = pp.0
        q.async {
            guard self.info[nid] != nil else { return }
            self.info[nid] = ["state": "running", "bytes": totalBytesWritten, "total": totalBytesExpectedToWrite]
        }
    }

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didFinishDownloadingTo location: URL) {
        guard let pp = parts(downloadTask) else { return }
        let nid = pp.0, file = pp.1
        let dest = dir.appendingPathComponent(file)
        let code = (downloadTask.response as? HTTPURLResponse)?.statusCode ?? 200
        if code >= 400 {
            q.sync { if self.info[nid] != nil { self.info[nid] = ["state": "failed", "bytes": 0, "total": -1, "reason": code]; self.save() } }
            return
        }
        try? FileManager.default.removeItem(at: dest)
        let ok = (try? FileManager.default.moveItem(at: location, to: dest)) != nil
        let size = ((try? FileManager.default.attributesOfItem(atPath: dest.path))?[.size] as? NSNumber)?.int64Value ?? 0
        q.sync {
            if self.info[nid] == nil { try? FileManager.default.removeItem(at: dest); return }
            self.info[nid] = ok ? ["state": "done", "bytes": size, "total": size] : ["state": "failed", "bytes": 0, "total": -1]
            self.save()
        }
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        guard let error = error, let pp = parts(task) else { return }
        let nid = pp.0
        if (error as NSError).code == NSURLErrorCancelled { return }
        q.async {
            guard self.info[nid] != nil, (self.info[nid]?["state"] as? String) != "done" else { return }
            self.info[nid] = ["state": "failed", "bytes": 0, "total": -1, "reason": (error as NSError).code]
            self.save()
        }
    }
}
