package com.zip2repo

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class GitHubUploader(private val token: String) {
    private val client = OkHttpClient.Builder()
        .callTimeout(5, TimeUnit.MINUTES)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun call(method: String, path: String, body: JSONObject? = null): JSONObject {
        val builder = Request.Builder()
            .url("https://api.github.com$path")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
        when (method) {
            "POST" -> builder.post((body ?: JSONObject()).toString().toRequestBody(jsonType))
            "PATCH" -> builder.patch((body ?: JSONObject()).toString().toRequestBody(jsonType))
            else -> builder.get()
        }
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(raw).optString("message") }.getOrNull()
                throw IOException("GitHub API ${response.code}: ${message ?: raw.take(300)}")
            }
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }

    fun createAndUpload(
        repoName: String,
        isPrivate: Boolean,
        description: String,
        entries: List<ZipFileEntry>,
        onProgress: (String) -> Unit
    ): String {
        val user = call("GET", "/user").getString("login")
        onProgress("Creating repository…")
        val repo = JSONObject()
            .put("name", repoName)
            .put("private", isPrivate)
            .put("description", description)
            .put("auto_init", true)
        call("POST", "/user/repos", repo)

        val repoPath = "/repos/$user/$repoName"
        val base = call("GET", "$repoPath/git/ref/heads/main")
            .getJSONObject("object").getString("sha")
        val baseCommit = call("GET", "$repoPath/git/commits/$base")
        val treeBase = baseCommit.getJSONObject("tree").getString("sha")

        val tree = JSONArray()
        entries.forEachIndexed { index, file ->
            onProgress("Uploading file ${index + 1}/${entries.size}: ${file.path}")
            val blob = JSONObject()
                .put("content", Base64.encodeToString(file.bytes, Base64.NO_WRAP))
                .put("encoding", "base64")
            val blobSha = call("POST", "$repoPath/git/blobs", blob).getString("sha")
            tree.put(JSONObject()
                .put("path", file.path)
                .put("mode", "100644")
                .put("type", "blob")
                .put("sha", blobSha))
        }

        onProgress("Creating commit…")
        val treeObject = JSONObject().put("base_tree", treeBase).put("tree", tree)
        val treeSha = call("POST", "$repoPath/git/trees", treeObject).getString("sha")
        val commit = JSONObject()
            .put("message", "Initial upload from ZIP2REPO")
            .put("tree", treeSha)
            .put("parents", JSONArray().put(base))
        val commitSha = call("POST", "$repoPath/git/commits", commit).getString("sha")
        call("PATCH", "$repoPath/git/refs/heads/main", JSONObject().put("sha", commitSha))
        return "https://github.com/$user/$repoName"
    }
}
