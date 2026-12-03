package data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import model.Categoria
import model.Endereco

@Entity(
    tableName = "usuarios",
    indices = [Index(value = ["email"], unique = true), Index(value = ["firebaseUid"], unique = true)]
)
internal data class UsuarioRow(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nome: String, val email: String, val nomeUsuario: String, val telefone: String,
    val foto: String? = null,
    val firebaseUid: String? = null
)

@Entity(
    tableName = "enderecos",
    foreignKeys = [
        ForeignKey(entity = UsuarioRow::class, parentColumns = ["id"],
            childColumns = ["usuarioId"], onDelete = ForeignKey.CASCADE)
    ]
)
internal data class EnderecoRow(
    @PrimaryKey val usuarioId: Int,
    @Embedded val endereco: Endereco
)

@Entity(
    tableName = "clientes",
    foreignKeys = [
        ForeignKey(entity = UsuarioRow::class, parentColumns = ["id"],
            childColumns = ["usuarioId"], onDelete = ForeignKey.CASCADE)
    ]
)
internal data class ClienteRow(
    @PrimaryKey val usuarioId: Int,
    val cpf: String, val saldoCentavos: Long = 0
)

@Entity(
    tableName = "prestadores",
    foreignKeys = [
        ForeignKey(entity = UsuarioRow::class, parentColumns = ["id"],
            childColumns = ["usuarioId"], onDelete = ForeignKey.CASCADE)
    ]
)
internal data class PrestadorRow(
    @PrimaryKey val usuarioId: Int,
    val cpfCnpj: String, val descricao: String, val areaOutros: String
)

@Entity(
    tableName = "categorias_prestador",
    primaryKeys = ["prestadorId", "categoria"],
    foreignKeys = [
        ForeignKey(entity = PrestadorRow::class, parentColumns = ["usuarioId"],
            childColumns = ["prestadorId"], onDelete = ForeignKey.CASCADE)
    ]
)
internal data class CategoriaPrestadorRow(
    val prestadorId: Int, val categoria: Categoria
)

@Entity(
    tableName = "anuncios",
    foreignKeys = [
        ForeignKey(entity = PrestadorRow::class, parentColumns = ["usuarioId"],
            childColumns = ["prestadorId"])
    ],
    indices = [Index("prestadorId"), Index(value = ["ativo", "categoria"])]
)
internal data class AnuncioRow(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val prestadorId: Int, val titulo: String, val categoria: Categoria,
    val valorCentavos: Long, val descricao: String, val ativo: Boolean = true,
    val imagemUrl: String? = null
)

@Entity(
    tableName = "contratacoes",
    foreignKeys = [
        ForeignKey(entity = ClienteRow::class, parentColumns = ["usuarioId"],
            childColumns = ["clienteId"]),
        ForeignKey(entity = AnuncioRow::class, parentColumns = ["id"],
            childColumns = ["anuncioId"])
    ],
    indices = [Index("clienteId"), Index("anuncioId"), Index(value = ["requisicao"], unique = true)]
)
internal data class ContratacaoRow(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val clienteId: Int, val anuncioId: Int, val valorCentavos: Long, val cashbackCentavos: Long,
    val titulo: String, val categoria: Categoria, val data: String = "", val horario: String = "",
    val observacoes: String = "", val requisicao: String? = null
)

@Entity(
    tableName = "avaliacoes",
    foreignKeys = [
        ForeignKey(entity = AnuncioRow::class, parentColumns = ["id"],
            childColumns = ["anuncioId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ContratacaoRow::class, parentColumns = ["id"],
            childColumns = ["contratacaoId"])
    ],
    indices = [Index("anuncioId"), Index(value = ["contratacaoId"], unique = true)]
)
internal data class AvaliacaoRow(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val anuncioId: Int, val nota: Double, val contratacaoId: Int? = null
)

@Entity(
    tableName = "conversas",
    foreignKeys = [
        ForeignKey(entity = ClienteRow::class, parentColumns = ["usuarioId"],
            childColumns = ["clienteId"]),
        ForeignKey(entity = PrestadorRow::class, parentColumns = ["usuarioId"],
            childColumns = ["prestadorId"])
    ],
    indices = [Index(value = ["clienteId", "prestadorId"], unique = true), Index("prestadorId")]
)
internal data class ConversaRow(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val clienteId: Int, val prestadorId: Int
)

@Entity(
    tableName = "mensagens",
    foreignKeys = [
        ForeignKey(entity = ConversaRow::class, parentColumns = ["id"],
            childColumns = ["conversaId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = UsuarioRow::class, parentColumns = ["id"],
            childColumns = ["autorId"])
    ],
    indices = [Index("conversaId"), Index("autorId")]
)
internal data class MensagemRow(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val conversaId: Int, val autorId: Int, val texto: String, val instante: Long
)

@Entity(tableName = "inicializacao")
internal data class InicializacaoRow(
    @PrimaryKey val id: Int = 1
)

@Dao
internal interface DracmaDao {
    @Query("SELECT EXISTS(SELECT 1 FROM inicializacao)")
    suspend fun inicializado(): Boolean

    @Insert suspend fun inserir(linha: UsuarioRow): Long
    @Insert suspend fun inserir(linha: EnderecoRow): Long
    @Insert suspend fun inserir(linha: ClienteRow): Long
    @Insert suspend fun inserir(linha: PrestadorRow): Long
    @Insert suspend fun inserir(linha: CategoriaPrestadorRow): Long
    @Insert suspend fun inserir(linha: AnuncioRow): Long
    @Insert suspend fun inserir(linha: ContratacaoRow): Long
    @Insert suspend fun inserir(linha: AvaliacaoRow): Long
    @Insert suspend fun inserir(linha: ConversaRow): Long
    @Insert suspend fun inserir(linha: MensagemRow): Long
    @Insert suspend fun inserir(linha: InicializacaoRow): Long

    @Query("SELECT * FROM usuarios")
    suspend fun usuarios(): List<UsuarioRow>

    @Query("SELECT * FROM enderecos")
    suspend fun enderecos(): List<EnderecoRow>

    @Query("SELECT * FROM clientes")
    suspend fun clientes(): List<ClienteRow>

    @Query("SELECT * FROM prestadores")
    suspend fun prestadores(): List<PrestadorRow>

    @Query("SELECT * FROM categorias_prestador")
    suspend fun categoriasPrestador(): List<CategoriaPrestadorRow>

    @Query("SELECT * FROM anuncios ORDER BY id")
    suspend fun anuncios(): List<AnuncioRow>

    @Query("SELECT * FROM contratacoes WHERE clienteId = :clienteId ORDER BY id")
    suspend fun contratacoes(clienteId: Int): List<ContratacaoRow>

    @Query("SELECT * FROM avaliacoes ORDER BY id")
    suspend fun avaliacoes(): List<AvaliacaoRow>

    @Query("SELECT * FROM conversas WHERE clienteId = :usuarioId OR prestadorId = :usuarioId")
    suspend fun conversas(usuarioId: Int): List<ConversaRow>

    @Query("""
        SELECT m.* FROM mensagens m JOIN conversas c ON m.conversaId = c.id
        WHERE c.clienteId = :usuarioId OR c.prestadorId = :usuarioId
        ORDER BY m.id
    """)
    suspend fun mensagens(usuarioId: Int): List<MensagemRow>

    @Query("SELECT * FROM usuarios WHERE email = :email")
    suspend fun usuario(email: String): UsuarioRow?

    @Query("SELECT * FROM usuarios WHERE firebaseUid = :uid")
    suspend fun usuarioFirebase(uid: String): UsuarioRow?

    @Query("UPDATE usuarios SET firebaseUid = :uid WHERE id = :id AND firebaseUid IS NULL")
    suspend fun vincularFirebase(id: Int, uid: String): Int

    @Query("UPDATE usuarios SET foto = :foto WHERE id = :id")
    suspend fun atualizarFoto(id: Int, foto: String?)

    @Query("SELECT * FROM anuncios WHERE id = :id")
    suspend fun anuncio(id: Int): AnuncioRow?

    @Query("SELECT * FROM contratacoes WHERE id = :id")
    suspend fun contratacao(id: Int): ContratacaoRow?

    @Query("SELECT * FROM contratacoes WHERE requisicao = :requisicao")
    suspend fun contratacaoPorRequisicao(requisicao: String): ContratacaoRow?

    @Query("SELECT EXISTS(SELECT 1 FROM contratacoes WHERE anuncioId = :anuncioId)")
    suspend fun temContratacoes(anuncioId: Int): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM avaliacoes WHERE contratacaoId = :contratacaoId)")
    suspend fun foiAvaliada(contratacaoId: Int): Boolean

    @Query("UPDATE clientes SET saldoCentavos = saldoCentavos + :valor WHERE usuarioId = :id AND saldoCentavos <= :limite - :valor")
    suspend fun creditar(id: Int, valor: Long, limite: Long): Int

    @Update
    suspend fun atualizar(anuncio: AnuncioRow)

    @Query("DELETE FROM anuncios WHERE id = :id AND prestadorId = :prestadorId")
    suspend fun excluirAnuncio(id: Int, prestadorId: Int)

    @Query("SELECT * FROM conversas WHERE clienteId = :clienteId AND prestadorId = :prestadorId")
    suspend fun conversaDoPar(clienteId: Int, prestadorId: Int): ConversaRow?

    @Query("SELECT * FROM conversas WHERE id = :id AND (clienteId = :usuarioId OR prestadorId = :usuarioId)")
    suspend fun conversaPermitida(id: Int, usuarioId: Int): ConversaRow?
}

@Database(
    entities = [
        UsuarioRow::class, EnderecoRow::class, ClienteRow::class, PrestadorRow::class,
        CategoriaPrestadorRow::class, AnuncioRow::class, ContratacaoRow::class,
        AvaliacaoRow::class, ConversaRow::class, MensagemRow::class, InicializacaoRow::class
    ],
    version = 3,
    exportSchema = true
)
internal abstract class DracmaDatabase : RoomDatabase() {
    abstract fun dao(): DracmaDao

    companion object {
        val MIGRACAO_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE usuarios ADD COLUMN foto TEXT")
                db.execSQL("ALTER TABLE anuncios ADD COLUMN imagemUrl TEXT")
            }
        }

        val MIGRACAO_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE usuarios ADD COLUMN firebaseUid TEXT")
                db.execSQL("CREATE UNIQUE INDEX index_usuarios_firebaseUid ON usuarios (firebaseUid)")
            }
        }

        fun abrir(context: Context): DracmaDatabase =
            Room.databaseBuilder(context.applicationContext, DracmaDatabase::class.java, "dracma.db")
                .addMigrations(MIGRACAO_1_2, MIGRACAO_2_3)
                .build()
    }
}
