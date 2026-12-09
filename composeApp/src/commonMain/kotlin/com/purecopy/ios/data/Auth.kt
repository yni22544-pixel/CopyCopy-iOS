package com.purecopy.ios.data

/** 拷贝漫画账号：Token + 昵称/头像（账号密码登录成功后一并写入）。 */
object Auth {
    private const val KEY_TOKEN = "copy_token"
    private const val KEY_NAME = "copy_name"
    private const val KEY_NICK = "copy_nick"
    private const val KEY_AVATAR = "copy_avatar"

    var token: String = Store.get(KEY_TOKEN).orEmpty().trim()
        private set

    var username: String = Store.get(KEY_NAME).orEmpty()
        private set

    var nickname: String = Store.get(KEY_NICK).orEmpty()
        private set

    var avatar: String = Store.get(KEY_AVATAR).orEmpty()
        private set

    val signedIn: Boolean get() = token.isNotBlank()

    val displayName: String get() = nickname.ifBlank { username }.ifBlank { "拷贝账号" }

    fun save(tokenValue: String, user: String = "", nick: String = "", avatarUrl: String = "") {
        token = tokenValue.trim()
        Store.put(KEY_TOKEN, token)
        if (user.isNotBlank()) {
            username = user.trim()
            Store.put(KEY_NAME, username)
        }
        if (nick.isNotBlank()) {
            nickname = nick.trim()
            Store.put(KEY_NICK, nickname)
        }
        if (avatarUrl.isNotBlank()) {
            avatar = avatarUrl.trim()
            Store.put(KEY_AVATAR, avatar)
        }
        Net.reloadClient()
    }

    fun saveProfile(profile: CopyProfile) = save(profile.token, profile.username, profile.nickname, profile.avatar)

    fun clear() {
        token = ""
        username = ""
        nickname = ""
        avatar = ""
        Store.put(KEY_TOKEN, "")
        Store.put(KEY_NAME, "")
        Store.put(KEY_NICK, "")
        Store.put(KEY_AVATAR, "")
        Net.reloadClient()
    }
}
