-- ============================================================
-- DataMe DB 스키마 덤프
--
-- 추출 기준 : 운영 서버(i15b204.p.ssafy.io) MySQL 8.0.46, 2026-08-09
-- 포함      : 테이블 19개 구조 전체 + relation_type(관계 유형) 기준 데이터
-- 제외      : 사용자 데이터 — 실사용자 계정·대화 내역이 들어 있어 개인정보 보호를 위해 제외했다
--
-- 적재 방법
--   mysql -u datame -p datame < datame_schema.sql
--
-- 참고
--   운영은 JPA ddl-auto=update 로 엔티티에서 스키마를 생성하므로,
--   이 파일은 그렇게 만들어진 결과를 그대로 덤프한 것이다.
--   ERD 의 기준은 backend/datame/src/main/java/com/b204/datame/**/domain 패키지의 엔티티다.
-- ============================================================

-- MySQL dump 10.13  Distrib 8.0.46, for Linux (x86_64)
--
-- Host: localhost    Database: datame
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `analysis_job`
--

DROP TABLE IF EXISTS `analysis_job`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `analysis_job` (
  `job_id` bigint NOT NULL AUTO_INCREMENT,
  `aes_key` varbinary(512) DEFAULT NULL,
  `crypt_text` mediumblob,
  `iv` binary(12) DEFAULT NULL,
  `relation_id` bigint DEFAULT NULL,
  `status` enum('ANALYZING','APPLIED','CANCELLED','COMPLETED','CREATED','FAILED','PARSING','QUEUED','REVIEW_REQUIRED','UPLOADED','VALIDATING') NOT NULL,
  `user_id` bigint NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `error_code` varchar(30) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`job_id`),
  KEY `FK44b0p3hwjw2r594k6pinvqjbk` (`user_id`),
  KEY `idx_analysis_job_cleanup` (`status`,`updated_at`,`job_id`),
  CONSTRAINT `FK44b0p3hwjw2r594k6pinvqjbk` FOREIGN KEY (`user_id`) REFERENCES `user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=143 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `attachment_type`
--

DROP TABLE IF EXISTS `attachment_type`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attachment_type` (
  `attachment_id` bigint NOT NULL AUTO_INCREMENT,
  `anxious_attachment` int NOT NULL,
  `avoidant_attachment` int NOT NULL,
  `secure_attachment` int NOT NULL,
  `profile_id` bigint NOT NULL,
  PRIMARY KEY (`attachment_id`),
  UNIQUE KEY `uk_attachment_type_profile` (`profile_id`),
  CONSTRAINT `FK3o325jio0jqehjnl2t17ngkb2` FOREIGN KEY (`profile_id`) REFERENCES `profile` (`profile_id`)
) ENGINE=InnoDB AUTO_INCREMENT=156 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `follow`
--

DROP TABLE IF EXISTS `follow`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `follow` (
  `follow_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `source_id` bigint NOT NULL,
  `target_id` bigint NOT NULL,
  PRIMARY KEY (`follow_id`),
  UNIQUE KEY `uk_follow_source_target` (`source_id`,`target_id`),
  KEY `idx_follow_source_id` (`source_id`),
  KEY `idx_follow_target_id` (`target_id`),
  CONSTRAINT `FK16onh6160m11y9b1cth5jwfga` FOREIGN KEY (`source_id`) REFERENCES `user` (`user_id`),
  CONSTRAINT `FKhjnjw85swlbgohpy3advuojwd` FOREIGN KEY (`target_id`) REFERENCES `user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=85 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `notification`
--

DROP TABLE IF EXISTS `notification`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notification` (
  `notification_id` bigint NOT NULL AUTO_INCREMENT,
  `content` varchar(500) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `is_read` bit(1) NOT NULL,
  `link` varchar(255) DEFAULT NULL,
  `read_at` datetime(6) DEFAULT NULL,
  `title` varchar(100) NOT NULL,
  `type` varchar(30) NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`notification_id`),
  KEY `idx_notification_user_created` (`user_id`,`created_at`,`notification_id`),
  CONSTRAINT `FKb0yvoep4h4k92ipon31wmdf7e` FOREIGN KEY (`user_id`) REFERENCES `user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=271 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `persona_chat`
--

DROP TABLE IF EXISTS `persona_chat`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `persona_chat` (
  `persona_chat_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `is_anonymous` bit(1) NOT NULL,
  `is_custom` bit(1) NOT NULL,
  `relation_name` varchar(100) NOT NULL,
  `title` varchar(120) NOT NULL,
  `owner_id` bigint NOT NULL,
  `visitor_id` bigint DEFAULT NULL,
  `is_owner_visible` bit(1) NOT NULL,
  `is_visitor_visible` bit(1) NOT NULL,
  PRIMARY KEY (`persona_chat_id`),
  KEY `idx_persona_chat_visitor` (`visitor_id`,`persona_chat_id`),
  KEY `idx_persona_chat_owner` (`owner_id`,`persona_chat_id`),
  CONSTRAINT `FK2xlfwjguyudtijy7w82bw3pja` FOREIGN KEY (`visitor_id`) REFERENCES `user` (`user_id`),
  CONSTRAINT `FKcimul8hj5r66v0u60ek41j2ra` FOREIGN KEY (`owner_id`) REFERENCES `user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=63 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `profile`
--

DROP TABLE IF EXISTS `profile`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `profile` (
  `profile_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `expression` int NOT NULL,
  `public` bit(1) NOT NULL,
  `participation_rate` int NOT NULL,
  `preference_energy` int NOT NULL,
  `reaction` int NOT NULL,
  `reply_speed` int NOT NULL,
  `stable_relationship` int NOT NULL,
  `relation_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `conversation_type` varchar(30) NOT NULL,
  `conversation_type_intro` varchar(100) NOT NULL,
  PRIMARY KEY (`profile_id`),
  KEY `idx_profile_current_lookup` (`user_id`,`relation_id`,`created_at`,`profile_id`),
  KEY `FKg0xrpxcd36ehogpxibgcip6tx` (`relation_id`),
  CONSTRAINT `FKawh070wpue34wqvytjqr4hj5e` FOREIGN KEY (`user_id`) REFERENCES `user` (`user_id`),
  CONSTRAINT `FKg0xrpxcd36ehogpxibgcip6tx` FOREIGN KEY (`relation_id`) REFERENCES `relation_type` (`relation_id`)
) ENGINE=InnoDB AUTO_INCREMENT=156 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `profile_share_setting`
--

DROP TABLE IF EXISTS `profile_share_setting`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `profile_share_setting` (
  `profile_share_setting_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `is_public` bit(1) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `relation_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`profile_share_setting_id`),
  UNIQUE KEY `uk_profile_share_setting_user_relation` (`user_id`,`relation_id`),
  KEY `FKg7xhhprxxd7m5fnoqn0q5wu7u` (`relation_id`),
  CONSTRAINT `FKg3eqg924rfsqq30nvlov59e65` FOREIGN KEY (`user_id`) REFERENCES `user` (`user_id`),
  CONSTRAINT `FKg7xhhprxxd7m5fnoqn0q5wu7u` FOREIGN KEY (`relation_id`) REFERENCES `relation_type` (`relation_id`)
) ENGINE=InnoDB AUTO_INCREMENT=42 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `profile_update_log`
--

DROP TABLE IF EXISTS `profile_update_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `profile_update_log` (
  `profile_update_log_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `log` varchar(255) NOT NULL,
  `relation_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`profile_update_log_id`),
  KEY `FKsq8t10irvu4ea16wnye30xy0b` (`relation_id`),
  KEY `FK1n81gvc61aq0lguhyjxq1sex3` (`user_id`),
  CONSTRAINT `FK1n81gvc61aq0lguhyjxq1sex3` FOREIGN KEY (`user_id`) REFERENCES `user` (`user_id`),
  CONSTRAINT `FKsq8t10irvu4ea16wnye30xy0b` FOREIGN KEY (`relation_id`) REFERENCES `relation_type` (`relation_id`)
) ENGINE=InnoDB AUTO_INCREMENT=63 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `public_chat`
--

DROP TABLE IF EXISTS `public_chat`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `public_chat` (
  `public_chat_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `relation_name` varchar(100) NOT NULL,
  `status` enum('APPROVED','FAILED','PENDING','PROCESSING') NOT NULL,
  `summary` varchar(120) DEFAULT NULL,
  `title` varchar(40) DEFAULT NULL,
  `persona_owner_id` bigint NOT NULL,
  `is_anonymous` bit(1) NOT NULL,
  `visitor_name` varchar(40) NOT NULL,
  `visitor_nickname` varchar(40) NOT NULL,
  `summary_error_code` enum('AI_TIMEOUT','AUTHENTICATION_FAILED','CONNECTION_FAILED','EXECUTOR_REJECTED','GENERATION_FAILED','INTERNAL_ERROR','INVALID_REQUEST','INVALID_RESPONSE','INVALID_TARGET','RATE_LIMITED','RESPONSE_ID_MISMATCH') DEFAULT NULL,
  `summary_processed_at` datetime(6) DEFAULT NULL,
  `summary_started_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`public_chat_id`),
  KEY `idx_public_chat_owner_status` (`persona_owner_id`,`status`,`public_chat_id`),
  CONSTRAINT `FK8tja1divpigj48uk5qqsytng9` FOREIGN KEY (`persona_owner_id`) REFERENCES `user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `public_chat_message`
--

DROP TABLE IF EXISTS `public_chat_message`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `public_chat_message` (
  `public_chat_message_id` bigint NOT NULL AUTO_INCREMENT,
  `content` text NOT NULL,
  `original_created_at` bigint NOT NULL,
  `role` enum('AI','USER') NOT NULL,
  `message_sequence` int NOT NULL,
  `source_message_id` bigint NOT NULL,
  `public_chat_id` bigint NOT NULL,
  PRIMARY KEY (`public_chat_message_id`),
  UNIQUE KEY `uk_public_chat_message_sequence` (`public_chat_id`,`message_sequence`),
  CONSTRAINT `FK1ql6d3akrqg7rbn2o4g3v9dnl` FOREIGN KEY (`public_chat_id`) REFERENCES `public_chat` (`public_chat_id`)
) ENGINE=InnoDB AUTO_INCREMENT=94 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `public_request`
--

DROP TABLE IF EXISTS `public_request`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `public_request` (
  `public_request_id` bigint NOT NULL AUTO_INCREMENT,
  `end_message_id` bigint NOT NULL,
  `is_anonymous` bit(1) NOT NULL,
  `requested_at` datetime(6) NOT NULL,
  `responded_at` datetime(6) DEFAULT NULL,
  `scope_type` enum('MESSAGE','PERIOD') NOT NULL,
  `start_message_id` bigint NOT NULL,
  `status` enum('APPROVED','PENDING','REJECTED') NOT NULL,
  `approver_id` bigint NOT NULL,
  `persona_chat_id` bigint NOT NULL,
  `requester_id` bigint NOT NULL,
  `public_chat_id` bigint DEFAULT NULL,
  PRIMARY KEY (`public_request_id`),
  UNIQUE KEY `UK1ymhkos7n9kuscvedt8ytf7xq` (`public_chat_id`),
  KEY `idx_public_request_persona_chat` (`persona_chat_id`,`public_request_id`),
  KEY `idx_public_request_requester` (`requester_id`,`status`,`public_request_id`),
  KEY `idx_public_request_approver` (`approver_id`,`status`,`public_request_id`),
  CONSTRAINT `FK3oliy2ncmu8ncd0dbo1k1fcy0` FOREIGN KEY (`persona_chat_id`) REFERENCES `persona_chat` (`persona_chat_id`),
  CONSTRAINT `FKcua6qry59fd062qrn79j13qa7` FOREIGN KEY (`public_chat_id`) REFERENCES `public_chat` (`public_chat_id`),
  CONSTRAINT `FKcye8fufot5t6k3rvjtx26q447` FOREIGN KEY (`requester_id`) REFERENCES `user` (`user_id`),
  CONSTRAINT `FKsuudsa5uj3n09v9n5jgucbkxn` FOREIGN KEY (`approver_id`) REFERENCES `user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `relation_type`
--

DROP TABLE IF EXISTS `relation_type`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `relation_type` (
  `relation_id` bigint NOT NULL AUTO_INCREMENT,
  `relation_type` varchar(10) NOT NULL,
  PRIMARY KEY (`relation_id`),
  UNIQUE KEY `UK7rnfemppkrcho2f7nrgntmboe` (`relation_type`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `setting`
--

DROP TABLE IF EXISTS `setting`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `setting` (
  `setting_id` bigint NOT NULL AUTO_INCREMENT,
  `all_alert_permission` bit(1) DEFAULT NULL,
  `analysis_alert` bit(1) DEFAULT NULL,
  `chat_alert` bit(1) DEFAULT NULL,
  `profile_visit_alert` bit(1) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  `follow_alert` bit(1) DEFAULT NULL,
  `public_request_alert` bit(1) NOT NULL,
  PRIMARY KEY (`setting_id`),
  UNIQUE KEY `UKspmdyplgiefgjc5p34bx39qaq` (`user_id`),
  CONSTRAINT `FK6m6uu5jsvuw8dm7d2vl8rolnr` FOREIGN KEY (`user_id`) REFERENCES `user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=38 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `social_login`
--

DROP TABLE IF EXISTS `social_login`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `social_login` (
  `social_login_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `platform` enum('GOOGLE','KAKAO','NAVER') NOT NULL,
  `platform_id` varchar(100) NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`social_login_id`),
  UNIQUE KEY `uk_social_login_platform_platform_id` (`platform`,`platform_id`),
  KEY `FKf17poggafa7bx8g6ya5pkkt58` (`user_id`),
  CONSTRAINT `FKf17poggafa7bx8g6ya5pkkt58` FOREIGN KEY (`user_id`) REFERENCES `user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=18 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `storage_cleanup_task`
--

DROP TABLE IF EXISTS `storage_cleanup_task`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `storage_cleanup_task` (
  `storage_cleanup_task` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `target` varchar(1024) NOT NULL,
  `task_type` enum('ACCESS_TOKEN_REVOCATION','MIRROR_CHAT','PERSONA_CHAT','REFRESH_TOKEN_REVOCATION','S3_OBJECT') NOT NULL,
  `user_id` bigint DEFAULT NULL,
  PRIMARY KEY (`storage_cleanup_task`)
) ENGINE=InnoDB AUTO_INCREMENT=134 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `user`
--

DROP TABLE IF EXISTS `user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user` (
  `user_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `login_type` enum('LOCAL','SOCIAL') NOT NULL,
  `name` varchar(40) DEFAULT NULL,
  `nickname` varchar(40) DEFAULT NULL,
  `password` varchar(100) DEFAULT NULL,
  `role` enum('ADMIN','GUEST','USER') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `user_imgae_url` varchar(255) DEFAULT NULL,
  `aes_key` varbinary(512) NOT NULL,
  `user_image_id` bigint DEFAULT NULL,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `UKob8kqyqqgmefl0aco34akdtpe` (`email`),
  UNIQUE KEY `UKn4swgcf30j6bmtb4l4cjryuym` (`nickname`),
  UNIQUE KEY `UKr10qcb2s6ga05opkd5o7oo9dk` (`user_image_id`),
  CONSTRAINT `FK8f10cke7w02e8wkt0mafbqj83` FOREIGN KEY (`user_image_id`) REFERENCES `user_image` (`user_image_id`)
) ENGINE=InnoDB AUTO_INCREMENT=46 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `user_image`
--

DROP TABLE IF EXISTS `user_image`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_image` (
  `user_image_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `file_key` varchar(255) DEFAULT NULL,
  `file_size` bigint DEFAULT NULL,
  `image_name` varchar(255) DEFAULT NULL,
  `image_path` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`user_image_id`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `word_analysis`
--

DROP TABLE IF EXISTS `word_analysis`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `word_analysis` (
  `word_analysis_id` bigint NOT NULL AUTO_INCREMENT,
  `ai_analysis` varchar(150) NOT NULL,
  `empathy_day_avg` int NOT NULL,
  `lmao_rate` int NOT NULL,
  `lol_rate` int NOT NULL,
  `observation` varchar(150) NOT NULL,
  `question_rate` int NOT NULL,
  `profile_id` bigint NOT NULL,
  PRIMARY KEY (`word_analysis_id`),
  UNIQUE KEY `uk_word_analysis_profile` (`profile_id`),
  CONSTRAINT `FK2jrrfji8qmyj84cyk1bh6v8xn` FOREIGN KEY (`profile_id`) REFERENCES `profile` (`profile_id`)
) ENGINE=InnoDB AUTO_INCREMENT=156 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `word_count`
--

DROP TABLE IF EXISTS `word_count`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `word_count` (
  `word_count_id` bigint NOT NULL AUTO_INCREMENT,
  `count` int NOT NULL,
  `word` varchar(30) NOT NULL,
  `profile_id` bigint NOT NULL,
  PRIMARY KEY (`word_count_id`),
  UNIQUE KEY `uk_word_count_profile_word` (`profile_id`,`word`),
  KEY `idx_word_count_profile_count` (`profile_id`,`count`),
  CONSTRAINT `FK4xikymcth9w5ui5d3ffgxjvcw` FOREIGN KEY (`profile_id`) REFERENCES `profile` (`profile_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3394 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed

-- 기준 데이터 (관계 유형)
-- MySQL dump 10.13  Distrib 8.0.46, for Linux (x86_64)
--
-- Host: localhost    Database: datame
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Dumping data for table `relation_type`
--

LOCK TABLES `relation_type` WRITE;
/*!40000 ALTER TABLE `relation_type` DISABLE KEYS */;
INSERT INTO `relation_type` VALUES (5,'colleague'),(4,'family'),(2,'friend'),(6,'other'),(1,'overall'),(3,'romantic');
/*!40000 ALTER TABLE `relation_type` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed
