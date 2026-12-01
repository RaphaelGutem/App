package com.example.ajudacidado.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ajudacidado.data.local.dao.ChatDao
import com.example.ajudacidado.data.local.entity.ChatMensagemEntity
import com.example.ajudacidado.domain.model.*
import com.example.ajudacidado.domain.usecase.ConversarDemandaUseCase
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoConversa(
    val entrada: String = "",
    val mensagens: List<MensagemConversa> = emptyList(),
    val enviando: Boolean = false,
    val erro: String? = null,
    val rascunho: RascunhoDemanda? = null
)

class NovaDemandaViewModel(
    assistente: AssistenteDemanda?,
    private val chatDao: ChatDao? = null,
    private val ownerUid: String = ""
) : ViewModel() {
    val disponivel = assistente != null
    private val conversar = assistente?.let { ConversarDemandaUseCase(it) }
    private val estadoMutavel = MutableStateFlow(EstadoConversa())
    private var consulta: Job? = null
    val estado = estadoMutavel.asStateFlow()

    init {
        if (chatDao != null && ownerUid.isNotBlank()) {
            viewModelScope.launch {
                chatDao.observarMensagens(ownerUid).collect { salvas ->
                    val historico = salvas.map {
                        MensagemConversa(
                            papel = runCatching { PapelMensagem.valueOf(it.papel) }.getOrDefault(PapelMensagem.USUARIO),
                            texto = it.texto
                        )
                    }
                    estadoMutavel.value = estadoMutavel.value.copy(mensagens = historico)
                }
            }
        }
    }

    private fun persistirMensagem(papel: PapelMensagem, texto: String) {
        if (chatDao == null || ownerUid.isBlank()) return
        val agora = System.currentTimeMillis()
        viewModelScope.launch {
            chatDao.inserir(ChatMensagemEntity(ownerUid = ownerUid, papel = papel.name, texto = texto, criadoEm = agora))
            runCatching {
                FirebaseFirestore.getInstance()
                    .collection("usuarios")
                    .document(ownerUid)
                    .collection("chat_mensagens")
                    .add(mapOf("papel" to papel.name, "texto" to texto, "criadoEm" to agora))
            }
        }
    }

    fun atualizarEntrada(texto: String) {
        if (!estado.value.enviando) estadoMutavel.value = estado.value.copy(entrada = texto, erro = null)
    }

    fun enviar() {
        val atual = estado.value
        val casoDeUso = conversar ?: return
        if (atual.enviando || atual.entrada.isBlank()) return
        if (atual.entrada.length > ConversarDemandaUseCase.MAX_TEXTO || atual.mensagens.size >= ConversarDemandaUseCase.MAX_MENSAGENS) {
            estadoMutavel.value = atual.copy(erro = "Limite da conversa atingido. Revise ou preencha o formulário manualmente.")
            return
        }
        val textoUsuario = atual.entrada.trim()
        estadoMutavel.value = atual.copy(entrada = "", enviando = true, erro = null)
        consulta = viewModelScope.launch {
            try {
                persistirMensagem(PapelMensagem.USUARIO, textoUsuario)
                val mensagens = atual.mensagens + MensagemConversa(PapelMensagem.USUARIO, textoUsuario)
                val resposta = casoDeUso(mensagens)
                currentCoroutineContext().ensureActive()
                persistirMensagem(PapelMensagem.ASSISTENTE, resposta.mensagem)
                estadoMutavel.value = EstadoConversa(
                    mensagens = mensagens + MensagemConversa(PapelMensagem.ASSISTENTE, resposta.mensagem),
                    rascunho = resposta.rascunho
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                estadoMutavel.value = atual.copy(
                    entrada = textoUsuario,
                    enviando = false,
                    erro = "Não foi possível consultar o assistente. Seu texto foi preservado; tente novamente ou use o formulário."
                )
            }
        }
    }

    fun limpar() {
        consulta?.cancel()
        estadoMutavel.value = EstadoConversa()
        if (chatDao != null && ownerUid.isNotBlank()) {
            viewModelScope.launch { chatDao.limparPorUsuario(ownerUid) }
        }
    }
}

class NovaDemandaViewModelFactory(
    private val assistente: AssistenteDemanda?,
    private val chatDao: ChatDao? = null,
    private val ownerUid: String = ""
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(NovaDemandaViewModel::class.java))
        @Suppress("UNCHECKED_CAST")
        return NovaDemandaViewModel(assistente, chatDao, ownerUid) as T
    }
}