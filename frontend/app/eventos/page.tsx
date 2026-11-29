'use client';

import { motion } from 'framer-motion';
import Image from 'next/image';
import { Mountain, Users, Trophy } from 'lucide-react';
import { FeaturedEvent } from './_components/FeaturedEvent';
import { AnnualCalendar } from './_components/AnnualCalendar';

export default function EventosPage() {
  return (
    <div className="min-h-screen bg-background">

      {/* Hero Section */}
<section className="relative pt-32 pb-10 lg:pt-28 lg:pb-16 overflow-hidden bg-foreground">

        <div className="absolute inset-0 z-0 opacity-80">
  <Image
    src="/assets/Images/salto_bike.jpg"
    alt="Ciclista de mountain bike em trilha de terra"
    fill
    className="object-cover object-[76%_center]"
    priority
  />

  <div className="absolute inset-0 bg-gradient-to-t from-foreground via-foreground/80 to-transparent" />
</div>
        <div className="container mx-auto px-4 relative z-20 text-center text-white">

          {/* Logo + STORE */}
          <motion.div
            initial={{ opacity: 0, scale: 0.9 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{ duration: 0.8 }}
            className="mb-26   mt-12 flex flex-col items-center opacity-90"
          >
            <Image
              src="/assets/dnstore_logo_white.png"
              alt="Desafio Natureza"
              width={300}
              height={150}
              className="object-contain drop-shadow-lg"
            />

            <div
              className="
                -mt-19
                ml-42
                inline-block
                text-brand-secondary
                text-5xl
                text-outline
                tracking-[-0.06em]
                drop-shadow-lg
                rotate-[-18deg]
              "
              style={{ fontFamily: 'DN' }}
            >
              STORE
            </div>
          </motion.div>

          {/* Subtítulo */}
          <motion.h1
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.8, delay: 0.4 }}
            className="text-lg md:text-2xl font-light mt-25 max-w-2xl mx-auto text-gray-200"
          >
            Onde cada trilha se transforma em uma nova história.
          </motion.h1>

        </div>
      </section>


      <FeaturedEvent />

      <AnnualCalendar />


      {/* Stats / Benefits Section */}
      <section className="py-20 bg-brand-primary border-t border-gray-100">

        <div className="container mx-auto px-4">

          <div className="grid grid-cols-1 md:grid-cols-3 gap-10">

            <motion.div
              initial={{ opacity: 0, y: 20 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true }}
              transition={{ duration: 0.8 }}
              className="text-center"
            >
              <div className="w-20 h-20 mx-auto bg-brand-red-primary/10 rounded-full flex items-center justify-center mb-6">
                <Trophy className="w-10 h-10 text-brand-red-primary" />
              </div>

              <h4 className="text-2xl font-black text-foreground mb-3">
                Competição Saudável
              </h4>

              <p className="text-black">
                Desafie a si mesmo e a outros ciclistas em percursos cuidadosamente planejados para todos os níveis.
              </p>
            </motion.div>


            <motion.div
              initial={{ opacity: 0, y: 20 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true }}
              transition={{ duration: 0.8, delay: 0.2 }}
              className="text-center"
            >
              <div className="w-20 h-20 mx-auto bg-brand-red-primary/10 rounded-full flex items-center justify-center mb-6">
                <Mountain className="w-10 h-10 text-brand-red-primary" />
              </div>

              <h4 className="text-2xl font-black text-foreground mb-3">
                Contato com a Natureza
              </h4>

              <p className="text-black">
                Explore paisagens incríveis, respire ar puro e conecte-se com o meio ambiente de forma sustentável.
              </p>
            </motion.div>


            <motion.div
              initial={{ opacity: 0, y: 20 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true }}
              transition={{ duration: 0.8, delay: 0.4 }}
              className="text-center"
            >
              <div className="w-20 h-20 mx-auto bg-brand-red-primary/10 rounded-full flex items-center justify-center mb-6">
                <Users className="w-10 h-10 text-brand-red-primary" />
              </div>

              <h4 className="text-2xl font-black text-foreground mb-3">
                Comunidade Unida
              </h4>

              <p className="text-black">
                Faça novas amizades, troque experiências e faça parte da família Desafio Natureza em cada etapa.
              </p>
            </motion.div>

          </div>
        </div>
      </section>

    </div>
  );
}